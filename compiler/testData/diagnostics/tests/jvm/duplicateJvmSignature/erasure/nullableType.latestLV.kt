// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -UNUSED_PARAMETER

fun foo(x: String) {}
fun foo(x: String?) {}

/* GENERATED_FIR_TAGS: functionDeclaration, nullableType */
