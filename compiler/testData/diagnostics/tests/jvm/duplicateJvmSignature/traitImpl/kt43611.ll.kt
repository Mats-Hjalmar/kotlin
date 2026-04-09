// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -UNUSED_PARAMETER

interface A {
    fun f(a: List<Int>): String = TODO()
    private fun f(a: List<String>): String = TODO()
}

class B : A

/* GENERATED_FIR_TAGS: classDeclaration, functionDeclaration, interfaceDeclaration */
