package com.zeitbuilder.zeitbuilder.generator;

import com.intellij.psi.CommonClassNames;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiField;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiModifier;
import com.intellij.psi.PsiParameter;
import com.intellij.psi.PsiRecordComponent;
import com.intellij.psi.PsiType;
import com.intellij.psi.PsiTypes;
import com.intellij.psi.util.PsiUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class CodeBuilderHelper {
	private static final String BUILDER_CLASS = "public static class Builder {";

	// Fragmentos del código fuente generado.
	private static final String PUBLIC = "public ";
	private static final String PROTECTED = "protected ";
	private static final String PRIVATE = "private ";
	private static final String THIS = "this.";
	private static final String OVERRIDE = "@java.lang.Override\n";
	private static final String TO_BUILDER_RETURN_NEW = " toBuilder() { return new ";
	private static final String NESTED_BUILDER = ".Builder";

	/*
	 * Builders extensibles (compatibles con herencia).
	 *
	 * Cada clase tiene un único builder concreto y no genérico llamado "<Clase>Builder", que extiende el
	 * builder de su superclase (si lo tiene) y sobrescribe cada setter fluido heredado con un tipo de retorno
	 * covariante. Así builder() y toBuilder() devuelven un subtipo de lo que devuelven los del padre, y
	 * ocultarlos o sobrescribirlos es Java válido sin tipos de retorno con comodín (Sonar S1452), tipos raw
	 * (S3740) ni casts sin comprobar que necesitarían @SuppressWarnings.
	 */

	public static String extensibleBuilderName(PsiClass psiClass) {
		return psiClass.getName() + "Builder";
	}

	/**
	 * El builder extensible declarado por la superclase directa ("<Super>Builder"), o null si la
	 * superclase es Object o no tiene un builder que se pueda extender.
	 */
	@Nullable
	public static PsiClass findParentExtensibleBuilder(PsiClass psiClass) {
		PsiClass superClass = psiClass.getSuperClass();
		if (superClass == null || CommonClassNames.JAVA_LANG_OBJECT.equals(superClass.getQualifiedName())) {
			return null;
		}
		PsiClass parentBuilder = superClass.findInnerClassByName(extensibleBuilderName(superClass), false);
		if (parentBuilder == null
			|| !parentBuilder.hasModifierProperty(PsiModifier.STATIC)
			|| parentBuilder.hasModifierProperty(PsiModifier.FINAL)) {
			return null;
		}
		return parentBuilder;
	}

	public static PsiMethod createExtensibleBuilderConstructor(PsiClass psiClass, List<PsiField> fields, @Nullable PsiClass parentBuilder) {
		StringBuilder body = new StringBuilder(PROTECTED).append(psiClass.getName())
			.append("(").append(extensibleBuilderName(psiClass)).append(" builder) {");

		if (parentBuilder != null && superHasBuilderConstructor(psiClass, parentBuilder)) {
			body.append("super(builder);");
		}

		fields.forEach(f -> body.append(THIS).append(f.getName()).append(" = builder.").append(f.getName()).append(";"));
		body.append("}");
		return JavaPsiFacade.getElementFactory(psiClass.getProject()).createMethodFromText(body.toString(), psiClass);
	}

	public static PsiClass createExtensibleBuilderClass(PsiClass psiClass, List<PsiField> fields, @Nullable PsiClass parentBuilder) {
		String className = psiClass.getName();
		String builderName = extensibleBuilderName(psiClass);
		boolean isAbstract = psiClass.hasModifierProperty(PsiModifier.ABSTRACT);

		StringBuilder text = new StringBuilder(PUBLIC);
		if (isAbstract) {
			text.append("abstract ");
		}
		text.append("static class ").append(builderName);
		if (parentBuilder != null) {
			text.append(" extends ").append(parentBuilder.getQualifiedName());
		}
		text.append(" {");

		fields.forEach(f -> text.append(PRIVATE).append(f.getType().getCanonicalText())
			.append(" ").append(f.getName()).append(";"));

		// Un constructor vacío para builder() y otro de copia para toBuilder() que llama al del builder
		// padre, para que también se copien los campos heredados.
		text.append(isAbstract ? PROTECTED : PUBLIC).append(builderName).append("() {}");
		text.append(PROTECTED).append(builderName).append("(").append(className).append(" source) {");
		if (parentBuilder != null && hasSourceConstructor(parentBuilder)) {
			text.append("super(source);");
		}
		fields.forEach(f -> text.append(THIS).append(f.getName()).append(" = source.").append(f.getName()).append(";"));
		text.append("}");

		fields.forEach(f -> text.append(PUBLIC).append(builderName).append(" ").append(f.getName()).append("(")
			.append(f.getType().getCanonicalText()).append(" ").append(f.getName()).append(") {")
			.append(THIS).append(f.getName()).append(" = ").append(f.getName()).append(";")
			.append("return this; }"));

		if (parentBuilder != null) {
			appendCovariantSetterOverrides(text, builderName, fields, parentBuilder);
			text.append(OVERRIDE);
		}
		if (isAbstract) {
			text.append(PUBLIC).append("abstract ").append(className).append(" build();");
		} else {
			text.append(PUBLIC).append(className).append(" build() { return new ").append(className).append("(this); }");
		}
		text.append("}");

		return toPsiInnerClass(psiClass, text.toString());
	}

	public static PsiMethod createExtensibleToBuilderMethod(PsiClass psiClass, boolean overridesParent) {
		String builderName = extensibleBuilderName(psiClass);
		String text = (overridesParent ? OVERRIDE : "")
					  + PUBLIC + builderName + TO_BUILDER_RETURN_NEW + builderName + "(this); }";
		return JavaPsiFacade.getElementFactory(psiClass.getProject()).createMethodFromText(text, psiClass);
	}

	public static PsiMethod createExtensibleBuilderMethod(PsiClass psiClass) {
		String builderName = extensibleBuilderName(psiClass);
		return JavaPsiFacade.getElementFactory(psiClass.getProject())
			.createMethodFromText(PUBLIC + "static " + builderName + " builder() { return new " + builderName + "(); }", psiClass);
	}

	private static void appendCovariantSetterOverrides(StringBuilder text, String builderName, List<PsiField> ownFields, PsiClass parentBuilder) {
		Set<String> ownSetters = ownFields.stream().map(PsiField::getName).collect(Collectors.toSet());
		findInheritedFluentSetters(parentBuilder).stream()
			.filter(setter -> !ownSetters.contains(setter.getName()))
			.forEach(setter -> {
				PsiParameter parameter = setter.getParameterList().getParameters()[0];
				text.append(OVERRIDE)
					.append(PUBLIC).append(builderName).append(" ").append(setter.getName()).append("(")
					.append(parameter.getType().getCanonicalText()).append(" ").append(parameter.getName()).append(") {")
					.append("super.").append(setter.getName()).append("(").append(parameter.getName()).append(");")
					.append("return this; }");
			});
	}

	/**
	 * Setters fluidos públicos disponibles en el builder padre, declarados ahí o más arriba: métodos de
	 * instancia con un parámetro que devuelven un builder de la jerarquía. Una entrada por firma.
	 */
	private static List<PsiMethod> findInheritedFluentSetters(PsiClass parentBuilder) {
		Map<String, PsiMethod> setters = new LinkedHashMap<>();
		for (PsiMethod method : parentBuilder.getAllMethods()) {
			if (isFluentSetterOf(method, parentBuilder)) {
				String signature = method.getName() + "(" + method.getParameterList().getParameters()[0].getType().getCanonicalText() + ")";
				setters.putIfAbsent(signature, method);
			}
		}
		return List.copyOf(setters.values());
	}

	private static boolean isFluentSetterOf(PsiMethod method, PsiClass builder) {
		if (method.isConstructor()
			|| !method.hasModifierProperty(PsiModifier.PUBLIC)
			|| method.hasModifierProperty(PsiModifier.STATIC)
			|| method.hasModifierProperty(PsiModifier.FINAL)
			|| method.getParameterList().getParametersCount() != 1) {
			return false;
		}
		PsiClass returned = PsiUtil.resolveClassInType(method.getReturnType());
		return returned != null && (builder.equals(returned) || builder.isInheritor(returned, true));
	}

	private static boolean superHasBuilderConstructor(PsiClass psiClass, PsiClass parentBuilder) {
		PsiClass superClass = psiClass.getSuperClass();
		return superClass != null && Arrays.stream(superClass.getConstructors())
			.anyMatch(c -> hasSingleParameterOf(c, parentBuilder) && !c.hasModifierProperty(PsiModifier.PRIVATE));
	}

	private static boolean hasSourceConstructor(PsiClass parentBuilder) {
		PsiClass owner = parentBuilder.getContainingClass();
		return owner != null && Arrays.stream(parentBuilder.getConstructors())
			.anyMatch(c -> hasSingleParameterOf(c, owner) && !c.hasModifierProperty(PsiModifier.PRIVATE));
	}

	private static boolean hasSingleParameterOf(PsiMethod method, PsiClass type) {
		PsiParameter[] parameters = method.getParameterList().getParameters();
		return parameters.length == 1 && type.equals(PsiUtil.resolveClassInType(parameters[0].getType()));
	}

	@NotNull
	public static PsiClass createRecordBuilderClass(PsiClass psiClass, List<PsiRecordComponent> components) {
		StringBuilder text = new StringBuilder(BUILDER_CLASS);

		appendFields(text, components.stream().map(c -> new FieldData(c.getType(), c.getName())).toList());
		appendFluentMethods(text, components.stream().map(c -> new FieldData(c.getType(), c.getName())).toList());

		text.append(PUBLIC).append(psiClass.getName()).append(" build() {")
			.append("return new ").append(psiClass.getName()).append("(");

		List<String> args = Arrays.stream(psiClass.getRecordComponents())
			.map(c -> components.contains(c) ? c.getName() : getDefaultValue(c.getType()))
			.toList();

		text.append(String.join(", ", args))
			.append(");}}");

		return toPsiInnerClass(psiClass, text.toString());
	}

	public static PsiMethod createRecordToBuilderMethod(PsiClass psiClass, List<PsiRecordComponent> components) {
		String bClass = psiClass.getName() + NESTED_BUILDER;
		String body = PUBLIC + bClass + TO_BUILDER_RETURN_NEW + bClass + "()"
					  + components.stream()
						  .map(c -> "." + c.getName() + "(" + THIS + c.getName() + "())")
						  .reduce("", String::concat)
					  + ";}";
		return JavaPsiFacade.getElementFactory(psiClass.getProject()).createMethodFromText(body, psiClass);
	}

	@NotNull
	public static PsiClass createBuilderClass(PsiClass psiClass, List<PsiField> fields) {
		StringBuilder text = new StringBuilder(BUILDER_CLASS);

		appendFields(text, fields.stream().map(f -> new FieldData(f.getType(), f.getName())).toList());
		appendFluentMethods(text, fields.stream().map(f -> new FieldData(f.getType(), f.getName())).toList());

		text.append(PUBLIC).append(psiClass.getName()).append(" build() {")
			.append("return new ").append(psiClass.getName()).append("(this);}}");

		return toPsiInnerClass(psiClass, text.toString());
	}

	public static PsiMethod createBuilderConstructor(PsiClass psiClass, List<PsiField> fields) {
		String body = PRIVATE + psiClass.getName() + "(Builder builder) {"
					  + fields.stream().map(f -> THIS + f.getName() + " = builder." + f.getName() + ";").reduce("", String::concat)
					  + "}";
		return JavaPsiFacade.getElementFactory(psiClass.getProject()).createMethodFromText(body, psiClass);
	}

	public static PsiMethod createNoArgsConstructor(PsiClass psiClass) {
		String body = PUBLIC + psiClass.getName() + "() {}";
		return JavaPsiFacade.getElementFactory(psiClass.getProject()).createMethodFromText(body, psiClass);
	}

	public static PsiMethod createToBuilderMethod(PsiClass psiClass, List<PsiField> fields) {
		String bClass = psiClass.getName() + NESTED_BUILDER;
		String body = PUBLIC + bClass + TO_BUILDER_RETURN_NEW + bClass + "()"
					  + fields.stream()
						  .map(f -> "." + f.getName() + "(" + THIS + f.getName() + ")")
						  .reduce("", String::concat)
					  + ";}";
		return JavaPsiFacade.getElementFactory(psiClass.getProject()).createMethodFromText(body, psiClass);
	}

	public static PsiMethod createBuilderMethod(PsiClass psiClass) {
		String bClass = psiClass.getName() + NESTED_BUILDER;
		return JavaPsiFacade.getElementFactory(psiClass.getProject())
			.createMethodFromText(PUBLIC + "static " + bClass + " builder() { return new " + bClass + "(); }", psiClass);
	}

	private static void appendFields(StringBuilder text, List<FieldData> fields) {
		fields.forEach(f -> text.append(PRIVATE).append(f.type().getCanonicalText())
			.append(" ").append(f.name()).append(";"));
	}

	private static void appendFluentMethods(StringBuilder text, List<FieldData> fields) {
		fields.forEach(f -> text.append(PUBLIC).append("Builder ").append(f.name()).append("(")
			.append(f.type().getCanonicalText()).append(" ").append(f.name()).append(") {")
			.append(THIS).append(f.name()).append(" = ").append(f.name()).append("; return this; }"));
	}

	private static PsiClass toPsiInnerClass(PsiClass psiClass, String text) {
		PsiClass dummyClass = JavaPsiFacade.getElementFactory(psiClass.getProject())
			.createClassFromText(text, psiClass);
		return dummyClass.getInnerClasses()[0];
	}

	private static String getDefaultValue(PsiType type) {
		if (PsiTypes.booleanType().equals(type)) return "false";
		if (PsiTypes.byteType().equals(type) || PsiTypes.shortType().equals(type) || PsiTypes.intType().equals(type))
			return "0";
		if (PsiTypes.longType().equals(type)) return "0L";
		if (PsiTypes.floatType().equals(type)) return "0.0f";
		if (PsiTypes.doubleType().equals(type)) return "0.0d";
		if (PsiTypes.charType().equals(type)) return "'\\u0000'";
		return "null";
	}

	private record FieldData(PsiType type, String name) {
	}
}
