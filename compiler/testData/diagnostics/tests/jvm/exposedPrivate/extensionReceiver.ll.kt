// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -NOTHING_TO_INLINE -UNUSED_EXPRESSION

private class C

private fun C.extension() { this }

private inline fun extensionReceiver() {  C().extension()  }

internal inline fun test() {
    extensionReceiver()
}

/* GENERATED_FIR_TAGS: classDeclaration, funWithExtensionReceiver, functionDeclaration, inline, thisExpression */
