// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// LANGUAGE: +ContextParameters
// DIAGNOSTICS: -NOTHING_TO_INLINE

private class C

private context(c: C?) fun contextC() { c }

private inline fun consumeWithContext() { with(null) { contextC() } }

internal inline fun test() {
    consumeWithContext()
}

/* GENERATED_FIR_TAGS: classDeclaration, functionDeclaration, functionDeclarationWithContext, inline, lambdaLiteral,
nullableType */
