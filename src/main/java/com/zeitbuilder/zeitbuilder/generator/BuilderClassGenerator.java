package com.zeitbuilder.zeitbuilder.generator;

import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiField;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiModifier;
import com.intellij.psi.PsiRecordComponent;
import com.intellij.psi.codeStyle.JavaCodeStyleManager;
import com.zeitbuilder.zeitbuilder.model.HierarchyType;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;

public class BuilderClassGenerator {

	private static final String BUILDER_METHOD = "builder";
	private static final String TO_BUILDER_METHOD = "toBuilder";
	private static final String BUILDER_CLASS = "Builder";

	public void generateBuilder(PsiClass psiClass, List<String> fieldNames, boolean includeInBuilder, HierarchyType hierarchyType) {
		removeBuilderArtifacts(psiClass);

		if (psiClass.isRecord()) {
			List<PsiRecordComponent> components = mapNamesToComponents(psiClass, fieldNames);
			generateRecordBuilder(psiClass, components, includeInBuilder);
		} else {
			List<PsiField> fields = mapNamesToFields(psiClass, fieldNames);
			if (hierarchyType == HierarchyType.EXTENSIBLE) {
				generateExtensibleClassBuilder(psiClass, fields, includeInBuilder);
			} else {
				generateClassBuilder(psiClass, fields, includeInBuilder);
			}
		}
	}

	private void generateRecordBuilder(PsiClass psiClass, List<PsiRecordComponent> components, boolean includeInBuilder) {
		PsiElement endOfClass = psiClass.getLastChild();
		PsiClass builderClass = (PsiClass) psiClass.addBefore(CodeBuilderHelper.createRecordBuilderClass(psiClass, components), endOfClass);

		PsiElement anchor = builderClass;
		PsiMethod toBuilderMethod = null;
		if (includeInBuilder) {
			toBuilderMethod = (PsiMethod) psiClass.addBefore(CodeBuilderHelper.createRecordToBuilderMethod(psiClass, components), builderClass);
			anchor = toBuilderMethod;
		}

		PsiMethod builderMethod = (PsiMethod) psiClass.addBefore(CodeBuilderHelper.createBuilderMethod(psiClass), anchor);
		formatClassCode(psiClass, builderClass, toBuilderMethod, builderMethod);
	}

	private void generateClassBuilder(PsiClass psiClass, List<PsiField> fields, boolean includeInBuilder) {
		PsiElement endOfClass = psiClass.getLastChild();

		// No se crea el constructor sin argumentos si hay campos final sin inicializar: no compilaría.
		if (!hasNoArgsConstructor(psiClass) && !hasUninitializedFinalFields(psiClass)) {
			psiClass.addBefore(CodeBuilderHelper.createNoArgsConstructor(psiClass), endOfClass);
		}

		psiClass.addBefore(CodeBuilderHelper.createBuilderConstructor(psiClass, fields), endOfClass);

		PsiClass builderClass = (PsiClass) psiClass.addBefore(CodeBuilderHelper.createBuilderClass(psiClass, fields), endOfClass);

		PsiElement anchor = builderClass;
		PsiMethod toBuilderMethod = null;
		if (includeInBuilder) {
			toBuilderMethod = (PsiMethod) psiClass.addBefore(CodeBuilderHelper.createToBuilderMethod(psiClass, fields), builderClass);
			anchor = toBuilderMethod;
		}

		PsiMethod builderMethod = (PsiMethod) psiClass.addBefore(CodeBuilderHelper.createBuilderMethod(psiClass), anchor);
		formatClassCode(psiClass, builderClass, toBuilderMethod, builderMethod);
	}

	private void generateExtensibleClassBuilder(PsiClass psiClass, List<PsiField> fields, boolean includeInBuilder) {
		PsiElement endOfClass = psiClass.getLastChild();

		if (!hasNoArgsConstructor(psiClass) && !hasUninitializedFinalFields(psiClass)) {
			psiClass.addBefore(CodeBuilderHelper.createNoArgsConstructor(psiClass), endOfClass);
		}

		PsiClass parentBuilder = CodeBuilderHelper.findParentExtensibleBuilder(psiClass);
		boolean isAbstract = psiClass.hasModifierProperty(PsiModifier.ABSTRACT);

		psiClass.addBefore(CodeBuilderHelper.createExtensibleBuilderConstructor(psiClass, fields, parentBuilder), endOfClass);

		PsiClass builderClass = (PsiClass) psiClass.addBefore(CodeBuilderHelper.createExtensibleBuilderClass(psiClass, fields, parentBuilder), endOfClass);

		// Una clase abstracta no se puede instanciar: su builder también es abstracto y solo sirve de base
		// para los builders de sus subclases, así que no se generan builder() ni toBuilder().
		PsiMethod toBuilderMethod = null;
		PsiMethod builderMethod = null;
		if (!isAbstract) {
			PsiElement anchor = builderClass;
			// Si el padre expone toBuilder(), hay que sobrescribirlo: si no, el heredado construiría en
			// silencio una instancia de la clase padre.
			boolean parentHasToBuilder = superDeclaresToBuilder(psiClass);
			if (includeInBuilder || parentHasToBuilder) {
				toBuilderMethod = (PsiMethod) psiClass.addBefore(CodeBuilderHelper.createExtensibleToBuilderMethod(psiClass, parentHasToBuilder), builderClass);
				anchor = toBuilderMethod;
			}
			builderMethod = (PsiMethod) psiClass.addBefore(CodeBuilderHelper.createExtensibleBuilderMethod(psiClass), anchor);
		}
		formatClassCode(psiClass, builderClass, toBuilderMethod, builderMethod);
	}

	private boolean superDeclaresToBuilder(PsiClass psiClass) {
		PsiClass superClass = psiClass.getSuperClass();
		if (superClass == null) {
			return false;
		}
		return Arrays.stream(superClass.findMethodsByName(TO_BUILDER_METHOD, true))
			.anyMatch(m -> m.getParameterList().isEmpty()
				&& !m.hasModifierProperty(PsiModifier.STATIC)
				&& !m.hasModifierProperty(PsiModifier.PRIVATE));
	}

	public void removeBuilderArtifacts(PsiClass psiClass) {
		for (PsiClass innerClass : psiClass.getInnerClasses()) {
			String name = innerClass.getName();
			// "Builder" = builder estándar (o base genérica antigua); "<Clase>Builder" = builder extensible;
			// "<Clase>BuilderImpl" = builder concreto antiguo de versiones anteriores.
			if (BUILDER_CLASS.equals(name)
				|| CodeBuilderHelper.extensibleBuilderName(psiClass).equals(name)
				|| (psiClass.getName() + "BuilderImpl").equals(name)) {
				innerClass.delete();
			}
		}
		String extensibleBuilderName = CodeBuilderHelper.extensibleBuilderName(psiClass);
		for (PsiMethod method : psiClass.getMethods()) {
			boolean isBuilderMethod = method.getName().equals(BUILDER_METHOD) || method.getName().equals(TO_BUILDER_METHOD);

			boolean isBuilderConstructor = false;
			if (method.isConstructor() && method.getParameterList().getParametersCount() == 1) {
				String paramTypeText = method.getParameterList().getParameters()[0].getType().getPresentableText();
				isBuilderConstructor = paramTypeText.equals(BUILDER_CLASS)
					|| paramTypeText.startsWith(BUILDER_CLASS + "<") // builder genérico antiguo
					|| paramTypeText.equals(extensibleBuilderName);
			}

			if ((isBuilderMethod && method.getParameterList().isEmpty()) || isBuilderConstructor) {
				method.delete();
			}
		}
	}

	@NotNull
	private List<PsiRecordComponent> mapNamesToComponents(PsiClass psiClass, List<String> names) {
		return Arrays.stream(psiClass.getRecordComponents())
			.filter(c -> names.contains(c.getName()))
			.toList();
	}

	@NotNull
	private List<PsiField> mapNamesToFields(PsiClass psiClass, List<String> names) {
		return Arrays.stream(psiClass.getFields())
			.filter(f -> names.contains(f.getName()))
			.toList();
	}

	private boolean hasNoArgsConstructor(PsiClass psiClass) {
		for (PsiMethod constructor : psiClass.getConstructors()) {
			if (constructor.getParameterList().isEmpty()) {
				return true;
			}
		}
		return false;
	}

	private boolean hasUninitializedFinalFields(PsiClass psiClass) {
		for (PsiField field : psiClass.getFields()) {
			if (field.hasModifierProperty(com.intellij.psi.PsiModifier.FINAL) && field.getInitializer() == null) {
				return true;
			}
		}
		return false;
	}

	public void formatClassCode(PsiClass psiClass, PsiElement builderClass, PsiMethod toBuilderMethod, PsiMethod builderMethod) {
		JavaCodeStyleManager styleManager = JavaCodeStyleManager.getInstance(psiClass.getProject());
		styleManager.shortenClassReferences(builderClass);
		if (toBuilderMethod != null) styleManager.shortenClassReferences(toBuilderMethod);
		if (builderMethod != null) styleManager.shortenClassReferences(builderMethod);
		styleManager.optimizeImports(psiClass.getContainingFile());
	}
}
