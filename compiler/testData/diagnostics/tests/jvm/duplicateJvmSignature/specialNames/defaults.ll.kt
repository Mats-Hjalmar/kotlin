// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -UNUSED_PARAMETER

class C {
    fun `a$default`(c: C, x: Int, m: Int, mh: Any) {}
    fun a(x: Int = 1) {}
}

/* GENERATED_FIR_TAGS: classDeclaration, functionDeclaration, integerLiteral */
