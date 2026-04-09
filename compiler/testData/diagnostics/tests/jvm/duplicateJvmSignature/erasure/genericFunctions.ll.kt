// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
fun <T> test2(x: List<T>) = x
fun test2(x: List<String>) = x

fun <T> List<T>.test2a() {}
fun List<String>.test2a() {}

fun <T : Any> test3(x: List<T>) = x
fun test3(x: List<Any>) = x

fun <T : Any> List<T>.test3a() {}
fun List<Any>.test3a() {}

fun <T> test4(x: Map<T, T>) = x
fun <K, V> test4(x: Map<K, V>) = x

fun <T> Map<T, T>.test4a() {}
fun <K, V> Map<K, V>.test4a() {}

class Inv<T>

fun <T> test6(x: Array<T>) = x
fun test6(x: Array<String>) = x

fun <T> test7(x: Inv<T>) = x
fun <T> Inv<T>.test7() {}

/* GENERATED_FIR_TAGS: classDeclaration, funWithExtensionReceiver, functionDeclaration, nullableType, typeConstraint,
typeParameter */
