package com.zeitbuilder.zeitbuilder.generator;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.projectRoots.JavaSdk;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiJavaFile;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.fixtures.DefaultLightProjectDescriptor;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import com.zeitbuilder.zeitbuilder.model.HierarchyType;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Genera builders extensibles sobre una jerarquía de tres niveles y comprueba que el resultado no tiene
 * errores de Java, es decir, que builder()/toBuilder() se ocultan y sobrescriben de forma válida sin tipos
 * de retorno con comodín.
 */
public class ExtensibleBuilderCompilationTest extends LightJavaCodeInsightFixtureTestCase {

	// El JDK con el que se ejecutan los tests, para que java.lang (String, Override...) se resuelva al analizar.
	private static final LightProjectDescriptor REAL_JDK = new DefaultLightProjectDescriptor(
		() -> JavaSdk.getInstance().createJdk("test-jdk", System.getProperty("java.home"), false));

	@Override
	protected @NotNull LightProjectDescriptor getProjectDescriptor() {
		return REAL_JDK;
	}

	public void testThreeLevelHierarchyHasNoErrors() {
		String testCode = """
            public class Manager extends Employee {
                private int teamSize;
            }
            class Employee extends Person {
                private String department;
            }
            abstract class Person {
                private String name;
            }
            """;

		PsiFile file = myFixture.configureByText("Manager.java", testCode);
		PsiClass[] classes = ((PsiJavaFile) file).getClasses();
		PsiClass manager = classes[0];
		PsiClass employee = classes[1];
		PsiClass person = classes[2];

		BuilderClassGenerator generator = new BuilderClassGenerator();
		WriteCommandAction.runWriteCommandAction(getProject(), () -> {
			generator.generateBuilder(person, List.of("name"), true, HierarchyType.EXTENSIBLE);
			generator.generateBuilder(employee, List.of("department"), true, HierarchyType.EXTENSIBLE);
			generator.generateBuilder(manager, List.of("teamSize"), false, HierarchyType.EXTENSIBLE);
		});

		List<HighlightInfo> errors = myFixture.doHighlighting(HighlightSeverity.ERROR);
		assertEmpty(file.getText(), errors);
		assertFalse(file.getText().contains("<?"));
	}
}
