// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// LANGUAGE: +JvmInlineMultiFieldValueClasses
// WITH_STDLIB

@JvmInline
value class A(val x: Int, val y: Int) {
    constructor(other: A): this(other.x, other.y)
    constructor(x: UInt, y: UInt): this(x.toInt(), y.toInt())
}

data class B(val x: UInt, val y: UInt) {
    constructor(other: A) : this(other.x, other.y)
    constructor(x: Int, y: Int) : this(x.toUInt(), y.toUInt())
}

/* GENERATED_FIR_TAGS: classDeclaration, data, primaryConstructor, propertyDeclaration, secondaryConstructor, value */
