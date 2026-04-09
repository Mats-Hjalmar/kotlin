// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -NOTHING_TO_INLINE

class C {
    private companion object {
        fun foo() = "OK"
    }

    private inline fun privateFun() = foo()
    internal inline fun test() = privateFun()
}

/* GENERATED_FIR_TAGS: classDeclaration, companionObject, functionDeclaration, inline, objectDeclaration, stringLiteral */
