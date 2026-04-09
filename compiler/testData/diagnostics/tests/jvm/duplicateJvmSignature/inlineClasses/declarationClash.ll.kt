// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// WITH_STDLIB

@JvmInline
value class A(val x: Int) {
    constructor(x: UInt): this(x.toInt())
}

data class B(val x: UInt) {
    constructor(x: Int) : this(x.toUInt())
}

/* GENERATED_FIR_TAGS: classDeclaration, data, primaryConstructor, propertyDeclaration, secondaryConstructor, value */
