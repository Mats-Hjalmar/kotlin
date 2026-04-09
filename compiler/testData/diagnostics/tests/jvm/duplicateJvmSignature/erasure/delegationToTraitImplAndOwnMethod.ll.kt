// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -UNUSED_PARAMETER

interface Foo<T> {
    fun foo(l: List<T>) {

    }
}

class Bar(f: Foo<String>): Foo<String> by f {
    fun foo(l: List<Int>) {}
}

class BarOther(f: Foo<String>): Foo<String> by f {
    override fun foo(l: List<String>) {}
}

/* GENERATED_FIR_TAGS: classDeclaration, functionDeclaration, inheritanceDelegation, interfaceDeclaration, nullableType,
override, primaryConstructor, typeParameter */
