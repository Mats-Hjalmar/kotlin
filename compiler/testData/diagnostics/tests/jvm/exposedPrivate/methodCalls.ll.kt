// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -NOTHING_TO_INLINE -UNUSED_PARAMETER

private class C {
    fun privateClassMember() {}
}

private fun produceC(): C = C()
private fun consumeC(c: C?) {}

private inline fun produceOnly() { produceC() }
private inline fun produceAndCallMember() { produceC().privateClassMember() }
private inline fun produceAndConsume() { consumeC(produceC()) }
private inline fun consumeOnly() { consumeC(null) }

internal inline fun test() {
    produceOnly()
    produceAndCallMember()
    produceAndConsume()
    consumeOnly()
}

/* GENERATED_FIR_TAGS: classDeclaration, functionDeclaration, inline, nullableType */
