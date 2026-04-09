// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
enum class A {
    A1,
    A2;

    fun valueOf(s: String): A = valueOf(s)

    fun valueOf() = "OK"

    fun values(): Array<A> = null!!

    fun values(x: String) = x
}

/* GENERATED_FIR_TAGS: checkNotNullCall, enumDeclaration, enumEntry, functionDeclaration, stringLiteral */
