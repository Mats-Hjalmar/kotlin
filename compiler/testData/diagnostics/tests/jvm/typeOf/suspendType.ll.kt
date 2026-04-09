// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// WITH_STDLIB

import kotlin.reflect.*

inline fun <reified X> f() = g<List<X>>()
inline fun <reified Y> g() = typeOf<Y>()

fun test() {
    typeOf<suspend () -> Int>()
    f<suspend (String) -> Unit>()

    typeOf<suspend Int.() -> List<String>>()
    f<suspend Unit.() -> Array<*>>()
}

/* GENERATED_FIR_TAGS: functionDeclaration, functionalType, inline, nullableType, reified, starProjection, suspend,
typeParameter, typeWithExtension */
