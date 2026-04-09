// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -NOTHING_TO_INLINE
// WITH_STDLIB

private class C

class Test {
    private companion object {
        @JvmField
        var privateField: C? = C()
    }

    private inline fun produce() { privateField }
    private inline fun consume() { privateField = null }

    internal inline fun test() {
        produce()
        consume()
    }
}

/* GENERATED_FIR_TAGS: assignment, classDeclaration, companionObject, functionDeclaration, inline, nullableType,
objectDeclaration, propertyDeclaration */
