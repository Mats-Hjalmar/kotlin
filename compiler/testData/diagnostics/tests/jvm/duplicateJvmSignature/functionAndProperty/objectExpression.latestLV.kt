// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
fun foo() =
    object {
        val x = 1
        fun getX() = 1
    }

/* GENERATED_FIR_TAGS: anonymousObjectExpression, functionDeclaration, integerLiteral, propertyDeclaration */
