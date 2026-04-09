// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// RUN_PIPELINE_TILL: BACKEND
// IGNORE_FIR_DIAGNOSTICS
// IGNORE_ERRORS
// LANGUAGE: +InlineClasses
// DIAGNOSTICS: -UNUSED_PARAMETER, -PLATFORM_CLASS_MAPPED_TO_KOTLIN, -INLINE_CLASS_DEPRECATED
// WITH_STDLIB

package kotlin.jvm

annotation class JvmInline

<!VALUE_CLASS_CANNOT_BE_CLONEABLE!>inline<!> class IC0(val a: Any): Cloneable

@JvmInline
<!VALUE_CLASS_CANNOT_BE_CLONEABLE!>value<!> class VC0(val a: Any): Cloneable

<!VALUE_CLASS_CANNOT_BE_CLONEABLE!>inline<!> class IC1(val a: Any): java.lang.Cloneable

@JvmInline
<!VALUE_CLASS_CANNOT_BE_CLONEABLE!>value<!> class VC1(val a: Any): java.lang.Cloneable

interface MyCloneable1: Cloneable

inline class IC2(val a: Any): <!UNRESOLVED_REFERENCE!>MyCloneable1<!>

@JvmInline
value class VC2(val a: Any): <!UNRESOLVED_REFERENCE!>MyCloneable1<!>

interface MyCloneable2: java.lang.Cloneable

inline class IC3(val a: Any): <!UNRESOLVED_REFERENCE!>MyCloneable2<!>

@JvmInline
value class VC3(val a: Any): <!UNRESOLVED_REFERENCE!>MyCloneable2<!>

/* GENERATED_FIR_TAGS: annotationDeclaration, classDeclaration, interfaceDeclaration, primaryConstructor,
propertyDeclaration, value */
