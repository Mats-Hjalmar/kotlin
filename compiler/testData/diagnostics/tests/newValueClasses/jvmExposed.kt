// IGNORE_BACKEND_K1: ANY
// RUN_PIPELINE_TILL: FRONTEND
// WITH_STDLIB
// LANGUAGE: +ValueClasses


@file:OptIn(ExperimentalStdlibApi::class)

<!VALUE_CLASS_WITHOUT_JVM_INLINE_ANNOTATION!>value<!> class PositiveInt1 @JvmExposeBoxed constructor(val value: Int) {
    @JvmExposeBoxed fun toInt(): Int = value
}

<!VALUE_CLASS_NOT_FINAL!>abstract<!> <!VALUE_CLASS_WITHOUT_JVM_INLINE_ANNOTATION!>value<!> class PositiveInt2 @JvmExposeBoxed constructor() {
    abstract val value: Int
    @JvmExposeBoxed fun toInt(): Int = value
}

<!VALUE_CLASS_NOT_FINAL!>sealed<!> <!VALUE_CLASS_WITHOUT_JVM_INLINE_ANNOTATION!>value<!> class PositiveInt3 @JvmExposeBoxed constructor() {
    abstract val value: Int
    @JvmExposeBoxed fun toInt(): Int = value
}

<!VALUE_CLASS_NOT_FINAL!>open<!> <!VALUE_CLASS_WITHOUT_JVM_INLINE_ANNOTATION!>value<!> class PositiveInt4 @JvmExposeBoxed constructor() {
    @JvmExposeBoxed fun toInt(): Int = 3
}

/* GENERATED_FIR_TAGS: annotationUseSiteTargetFile, classDeclaration, classReference, functionDeclaration,
primaryConstructor, propertyDeclaration, value */
