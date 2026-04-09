// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -NOTHING_TO_INLINE
// IGNORE_FIR_DIAGNOSTICS

private class C

private inline fun privateFun() = C()

internal open class A {
    protected inline fun test() {
        <!LESS_VISIBLE_TYPE_IN_INLINE_ACCESSED_SIGNATURE_ERROR!>privateFun<!>()
    }
}

/* GENERATED_FIR_TAGS: classDeclaration, functionDeclaration, inline */
