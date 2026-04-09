// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// LANGUAGE: +ContextParameters
// IGNORE_ERRORS
// FILE: JavaInterface.java
public interface JavaInterface {
    String foo(String a, String b);
    String getB(String a);
}

// FILE: KotlinContextInterface.kt
interface KotlinContextInterface {
    context(a: String)
    fun foo(b: String): String

    context(a: String)
    val b: String
}

// FILE: test.kt
interface Intersection : KotlinContextInterface, JavaInterface

interface IntersectionWithOverride : KotlinContextInterface, JavaInterface {
    context(a: String)
    override fun foo(b: String): String

    context(a: String)
    override val b: String
        get() = ""
}

/* GENERATED_FIR_TAGS: functionDeclaration, functionDeclarationWithContext, getter, interfaceDeclaration, javaType,
override, propertyDeclaration, propertyDeclarationWithContext, stringLiteral */
