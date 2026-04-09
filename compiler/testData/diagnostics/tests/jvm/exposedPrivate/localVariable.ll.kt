// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -NOTHING_TO_INLINE -UNUSED_VARIABLE

private class C

private inline fun simple() {
    val c: C? = null
}

private inline fun generic() {
    // Cannot detect this usage of C because there's only an erased type in LocalVariableTable.
    val c: List<C>? = null
}

internal inline fun test() {
    simple()
    generic()
}

/* GENERATED_FIR_TAGS: classDeclaration, functionDeclaration, inline, localProperty, nullableType, propertyDeclaration */
