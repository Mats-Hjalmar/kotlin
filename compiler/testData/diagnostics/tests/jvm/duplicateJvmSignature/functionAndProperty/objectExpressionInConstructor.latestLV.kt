// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
class Outer {
    val x = object {
        val x = 1
        fun getX() = 1
    }
}

/* GENERATED_FIR_TAGS: anonymousObjectExpression, classDeclaration, functionDeclaration, integerLiteral,
propertyDeclaration */
