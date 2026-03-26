// RUN_PIPELINE_TILL: BACKEND
// WITH_STDLIB
// LANGUAGE: +ValueClasses

// MODULE: m1-common
// FILE: common.kt
expect value class Final(val value: String = "")
expect value class Final1<!INLINE_CLASS_CONSTRUCTOR_WRONG_PARAMETERS_SIZE, INLINE_CLASS_CONSTRUCTOR_WRONG_PARAMETERS_SIZE{JVM}!>(val value1: String = "", val value2: String = "")<!>
expect <!VALUE_CLASS_NOT_FINAL, VALUE_CLASS_NOT_FINAL{JVM}!>abstract<!> value class Abstract(value: String = "")
expect <!VALUE_CLASS_NOT_FINAL, VALUE_CLASS_NOT_FINAL{JVM}!>sealed<!> value class Sealed(value: String = "")


// MODULE: m2-jvm()()(m1-common)
// FILE: jvm.kt
actual <!VALUE_CLASS_WITHOUT_JVM_INLINE_ANNOTATION!>value<!> class Final actual constructor(val value: String)
actual <!VALUE_CLASS_WITHOUT_JVM_INLINE_ANNOTATION!>value<!> class Final1 actual constructor<!INLINE_CLASS_CONSTRUCTOR_WRONG_PARAMETERS_SIZE!>(val <!ACTUAL_MISSING!>value1<!>: String, val <!ACTUAL_MISSING!>value2<!>: String)<!>
actual <!VALUE_CLASS_NOT_FINAL!>abstract<!> <!VALUE_CLASS_WITHOUT_JVM_INLINE_ANNOTATION!>value<!> class Abstract actual constructor(value: String)
actual <!VALUE_CLASS_NOT_FINAL!>sealed<!> <!VALUE_CLASS_WITHOUT_JVM_INLINE_ANNOTATION!>value<!> class Sealed actual constructor(value: String)

sealed class A : Sealed()

fun test() {
    Final() // KT-60476 Fixed in K2
    object : Abstract() {}
}

/* GENERATED_FIR_TAGS: actual, annotationDeclaration, classDeclaration, expect, functionDeclaration, integerLiteral,
primaryConstructor, propertyDeclaration, stringLiteral, value */
