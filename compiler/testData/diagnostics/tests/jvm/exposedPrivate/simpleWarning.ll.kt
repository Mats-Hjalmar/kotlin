// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -NOTHING_TO_INLINE
// LANGUAGE: -ForbidExposingLessVisibleTypesInInline

private class C

private inline fun privateFun() { C() }

internal inline fun test() {
    privateFun()
}

/* GENERATED_FIR_TAGS: classDeclaration, functionDeclaration, inline */
