// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -UNUSED_PARAMETER

fun foo(vararg x: Int) {}
fun foo(x: IntArray) {}

fun foo(vararg x: Int?) {}
fun foo(x: Array<Int>) {}

fun foo(vararg nn: Number) {}
fun foo(nn: Array<out Number>) {}

/* GENERATED_FIR_TAGS: functionDeclaration, outProjection, vararg */
