// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -UNUSED_PARAMETER

fun <T> foo(x: T): T {null!!}
fun foo(x: Any): Any {null!!}

/* GENERATED_FIR_TAGS: checkNotNullCall, functionDeclaration, nullableType, typeParameter */
