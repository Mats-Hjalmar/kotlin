// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
class Outer {
    fun foo() {
        class C {
            val x = 1
            fun getX() = 1
        }
    }
}

/* GENERATED_FIR_TAGS: classDeclaration, functionDeclaration, integerLiteral, localClass, propertyDeclaration */
