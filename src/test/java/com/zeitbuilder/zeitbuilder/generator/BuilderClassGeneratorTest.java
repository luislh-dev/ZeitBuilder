package com.zeitbuilder.zeitbuilder.generator;

import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.PsiMethod;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.Arrays;
import java.util.List;

public class BuilderClassGeneratorTest extends BasePlatformTestCase {

	private BuilderClassGenerator builderClassGenerator;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		builderClassGenerator = new BuilderClassGenerator();
	}

	public void testGenerateBuilderCreatesCorrectStructure() {
		String testCode = """
            public class Person {
                private String name;
                private int age;
            }
            """;

		PsiFile file = myFixture.configureByText("Person.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0];

		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("name", "age"), false, com.zeitbuilder.zeitbuilder.model.HierarchyType.STANDARD)
		);

		PsiClass[] innerClasses = psiClass.getInnerClasses();
		assertEquals(1, innerClasses.length);
		assertEquals("Builder", innerClasses[0].getName());

		PsiMethod[] methods = psiClass.getMethods();
		assertTrue(Arrays.stream(methods).anyMatch(m -> "builder".equals(m.getName())));

		assertTrue(Arrays.stream(methods).anyMatch(m ->
			m.isConstructor() &&
			m.getParameterList().getParametersCount() == 1 &&
			m.getParameterList().getParameters()[0].getType().getPresentableText().equals("Builder")
		));

		assertFalse(Arrays.stream(methods).anyMatch(m -> "toBuilder".equals(m.getName())));
	}

	public void testGenerateBuilderWithToBuilderMethod() {
		String testCode = """
            public class Person {
                private String name;
                private int age;
            }
            """;

		PsiFile file = myFixture.configureByText("Person.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0];

		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("name", "age"), true, com.zeitbuilder.zeitbuilder.model.HierarchyType.STANDARD)
		);

		PsiClass[] innerClasses = psiClass.getInnerClasses();
		assertEquals(1, innerClasses.length);

		PsiClass builderClass = innerClasses[0];
		assertEquals("Builder", builderClass.getName());

		PsiMethod[] builderMethods = builderClass.getMethods();
		assertTrue(Arrays.stream(builderMethods).anyMatch(m -> "name".equals(m.getName())));
		assertTrue(Arrays.stream(builderMethods).anyMatch(m -> "age".equals(m.getName())));
		assertTrue(Arrays.stream(builderMethods).anyMatch(m -> "build".equals(m.getName())));

		PsiMethod[] mainClassMethods = psiClass.getMethods();
		assertTrue(Arrays.stream(mainClassMethods).anyMatch(m -> "builder".equals(m.getName())));
		assertTrue(Arrays.stream(mainClassMethods).anyMatch(m -> "toBuilder".equals(m.getName())));
	}

	public void testGenerateBuilderCreatesNoArgsConstructorWhenNoFinalFields() {
		String testCode = """
            public class Person {
                private String name;
            }
            """;

		PsiFile file = myFixture.configureByText("Person.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0];

		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("name"), false, com.zeitbuilder.zeitbuilder.model.HierarchyType.STANDARD)
		);

		PsiMethod[] constructors = psiClass.getConstructors();
		assertTrue("Class should have a no-args constructor",
			Arrays.stream(constructors).anyMatch(m -> m.getParameterList().isEmpty()));

		assertTrue("Class should have a private Builder constructor",
			Arrays.stream(constructors).anyMatch(m ->
				m.getParameterList().getParametersCount() == 1 &&
				m.getParameterList().getParameters()[0].getType().getPresentableText().equals("Builder")
			));
	}

	public void testGenerateBuilderDoesNotCreateNoArgsConstructorWhenFinalFieldUsed() {
		String testCode = """
            public class Person {
                private final String identifier;
                private String name;
            }
            """;

		PsiFile file = myFixture.configureByText("Person.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0];

		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("name", "identifier"), false, com.zeitbuilder.zeitbuilder.model.HierarchyType.STANDARD)
		);

		PsiMethod[] constructors = psiClass.getConstructors();
		assertFalse("Class should NOT have a no-args constructor due to uninitialized final field",
			Arrays.stream(constructors).anyMatch(m -> m.getParameterList().isEmpty()));

		assertTrue("Class should still have a private Builder constructor",
			Arrays.stream(constructors).anyMatch(m ->
				m.getParameterList().getParametersCount() == 1 &&
				m.getParameterList().getParameters()[0].getType().getPresentableText().equals("Builder")
			));
	}

	public void testGenerateRecordBuilderWithMissingFields() {
		String testCode = """
            public record Country(String name, int population, boolean active) {
            }
            """;

		PsiFile file = myFixture.configureByText("Country.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0];

		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("name"), false, com.zeitbuilder.zeitbuilder.model.HierarchyType.STANDARD)
		);

		PsiClass builderClass = psiClass.getInnerClasses()[0];
		PsiMethod buildMethod = Arrays.stream(builderClass.getMethods())
			.filter(m -> "build".equals(m.getName()))
			.findFirst().orElseThrow();

		assertTrue(buildMethod.getText().contains("return new Country(name, 0, false);"));
	}

	public void testGenerateRecordBuilderWithAllFields() {
		String testCode = """
            public record Country(String name, String code) {
            }
            """;

		PsiFile file = myFixture.configureByText("Country.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0];

		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("name", "code"), true, com.zeitbuilder.zeitbuilder.model.HierarchyType.STANDARD)
		);

		PsiClass builderClass = psiClass.getInnerClasses()[0];
		PsiMethod buildMethod = Arrays.stream(builderClass.getMethods())
			.filter(m -> "build".equals(m.getName()))
			.findFirst().orElseThrow();

		assertTrue(buildMethod.getText().contains("return new Country(name, code);"));
		
		PsiMethod toBuilderMethod = Arrays.stream(psiClass.getMethods())
			.filter(m -> "toBuilder".equals(m.getName()))
			.findFirst().orElseThrow();
			
		assertTrue(toBuilderMethod.getText().contains("new Builder().name(this.name()).code(this.code())"));
	}

	public void testRemoveBuilderArtifacts() {
		String testCode = """
            public class Person {
                private String name;
            
                private Person(Builder builder) {
                    this.name = builder.name;
                }
            
                public static Builder builder() {
                    return new Builder();
                }
            
                public Builder toBuilder() {
                    return new Builder().name(this.name);
                }
            
                public static class Builder {
                    private String name;
            
                    public Builder name(String name) {
                        this.name = name;
                        return this;
                    }
            
                    public Person build() {
                        return new Person(this);
                    }
                }
            }
            """;

		PsiFile file = myFixture.configureByText("Person.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0];

		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.removeBuilderArtifacts(psiClass)
		);

		assertEquals(0, psiClass.getInnerClasses().length);

		PsiMethod[] methods = psiClass.getMethods();
		assertFalse(Arrays.stream(methods).anyMatch(m -> "builder".equals(m.getName())));
		assertFalse(Arrays.stream(methods).anyMatch(m -> "toBuilder".equals(m.getName())));
		assertFalse(Arrays.stream(methods).anyMatch(m ->
			m.isConstructor() &&
			m.getParameterList().getParametersCount() == 1 &&
			m.getParameterList().getParameters()[0].getType().getPresentableText().equals("Builder")
		));
	}

	public void testGenerateExtensibleBuilderCreatesCorrectStructure() {
		String testCode = """
            public class Employee extends Person {
                private String department;
            }
            class Person {
                private String name;
            }
            """;

		PsiFile file = myFixture.configureByText("Employee.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0]; // Employee

		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("department"), false, com.zeitbuilder.zeitbuilder.model.HierarchyType.EXTENSIBLE)
		);

		PsiClass[] innerClasses = psiClass.getInnerClasses();
		assertEquals(1, innerClasses.length);
		assertEquals("EmployeeBuilder", innerClasses[0].getName());
		assertFalse("Builder must not be generic", innerClasses[0].hasTypeParameters());
		assertFalse("Builder must stay extensible", innerClasses[0].hasModifierProperty("final"));

		PsiMethod[] methods = psiClass.getMethods();
		PsiMethod builderMethod = Arrays.stream(methods).filter(m -> "builder".equals(m.getName())).findFirst().orElseThrow();
		assertEquals("EmployeeBuilder", builderMethod.getReturnType().getPresentableText());

		assertTrue("Missing protected constructor taking EmployeeBuilder", Arrays.stream(methods).anyMatch(m ->
				m.isConstructor() &&
				m.hasModifierProperty("protected") &&
				m.getParameterList().getParametersCount() == 1 &&
				m.getParameterList().getParameters()[0].getType().getPresentableText().equals("EmployeeBuilder")
		));
		assertFalse("Parent has no builder: must not call super(builder)", psiClass.getText().contains("super(builder)"));

		assertFalse("Should not have toBuilder by default", Arrays.stream(methods).anyMatch(m -> "toBuilder".equals(m.getName())));
	}

	public void testGenerateExtensibleBuilderWithToBuilderMethod() {
		String testCode = """
            public class Developer {
                private String language;
            }
            """;

		PsiFile file = myFixture.configureByText("Developer.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0];

		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("language"), true, com.zeitbuilder.zeitbuilder.model.HierarchyType.EXTENSIBLE)
		);

		PsiMethod[] mainClassMethods = psiClass.getMethods();
		assertTrue("Missing builder() method", Arrays.stream(mainClassMethods).anyMatch(m -> "builder".equals(m.getName())));
		assertTrue("Missing toBuilder() method", Arrays.stream(mainClassMethods).anyMatch(m -> "toBuilder".equals(m.getName())));
	}

	public void testGenerateExtensibleBuilderMultipleTimesDoesNotDuplicateConstructor() {
		String testCode = """
            public class Developer extends Person {
                private String language;
            }
            class Person {
                private String name;
            }
            """;

		PsiFile file = myFixture.configureByText("Developer.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0];

		// Primera generación
		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("language"), false, com.zeitbuilder.zeitbuilder.model.HierarchyType.EXTENSIBLE)
		);
		long constructorsFirstGen = Arrays.stream(psiClass.getConstructors()).count();

		// Segunda generación (simula que el usuario regenera el builder sobre la misma clase)
		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("language"), false, com.zeitbuilder.zeitbuilder.model.HierarchyType.EXTENSIBLE)
		);
		long constructorsSecondGen = Arrays.stream(psiClass.getConstructors()).count();

		assertEquals("Generating builder multiple times should properly delete the previous protected constructor",
			constructorsFirstGen, constructorsSecondGen);
		assertEquals("Generating builder multiple times should not duplicate the builder class",
			1, psiClass.getInnerClasses().length);
	}

	public void testExtensibleBuilderOfAbstractClassUsesCanonicalModifierOrder() {
		String testCode = """
            public abstract class Developer {
                private String language;
            }
            """;

		PsiFile file = myFixture.configureByText("Developer.java", testCode);
		PsiClass psiClass = ((PsiJavaFile) file).getClasses()[0];

		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () ->
			builderClassGenerator.generateBuilder(psiClass, List.of("language"), true, com.zeitbuilder.zeitbuilder.model.HierarchyType.EXTENSIBLE)
		);

		PsiClass builder = Arrays.stream(psiClass.getInnerClasses())
			.filter(c -> "DeveloperBuilder".equals(c.getName()))
			.findFirst().orElseThrow();

		// Sonar java:S1124 - los modificadores deben seguir el orden canónico (abstract antes que static).
		assertTrue("Builder of an abstract class should be declared 'public abstract static'",
			builder.getText().contains("public abstract static class DeveloperBuilder"));
		assertFalse("Builder must not use 'static abstract' order", builder.getText().contains("static abstract"));

		// Una clase abstracta no se puede instanciar, así que no se generan métodos factoría.
		PsiMethod[] methods = psiClass.getMethods();
		assertFalse(Arrays.stream(methods).anyMatch(m -> "builder".equals(m.getName())));
		assertFalse(Arrays.stream(methods).anyMatch(m -> "toBuilder".equals(m.getName())));
	}

	public void testExtensibleBuilderHierarchyUsesCovariantOverridesWithoutWildcards() {
		String testCode = """
            public class Employee extends Person {
                private String department;
            }
            class Person {
                private String name;
                private int age;
            }
            """;

		PsiFile file = myFixture.configureByText("Employee.java", testCode);
		PsiClass employee = ((PsiJavaFile) file).getClasses()[0];
		PsiClass person = ((PsiJavaFile) file).getClasses()[1];

		// Primero se genera el padre, para que el hijo pueda extender su builder.
		WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () -> {
			builderClassGenerator.generateBuilder(person, List.of("name", "age"), true, com.zeitbuilder.zeitbuilder.model.HierarchyType.EXTENSIBLE);
			builderClassGenerator.generateBuilder(employee, List.of("department"), false, com.zeitbuilder.zeitbuilder.model.HierarchyType.EXTENSIBLE);
		});

		PsiClass employeeBuilder = employee.findInnerClassByName("EmployeeBuilder", false);
		assertNotNull(employeeBuilder);
		assertEquals("PersonBuilder", employeeBuilder.getSuperClass().getName());

		// Los setters heredados se sobrescriben para devolver el builder del hijo.
		for (String setter : List.of("name", "age", "department")) {
			PsiMethod method = employeeBuilder.findMethodsByName(setter, false)[0];
			assertEquals(setter, "EmployeeBuilder", method.getReturnType().getPresentableText());
		}

		// toBuilder() se hereda de Person, así que se sobrescribe aunque no se haya pedido, y el constructor
		// de copia llama al del builder padre para conservar los campos heredados.
		PsiMethod toBuilder = employee.findMethodsByName("toBuilder", false)[0];
		assertEquals("EmployeeBuilder", toBuilder.getReturnType().getPresentableText());
		assertTrue(employeeBuilder.getText().contains("super(source);"));
		assertTrue(employee.getText().contains("super(builder);"));

		String text = file.getText();
		assertFalse("No wildcard types (Sonar S1452)", text.contains("<?"));
		assertFalse("No @SuppressWarnings", text.contains("SuppressWarnings"));
	}
}
