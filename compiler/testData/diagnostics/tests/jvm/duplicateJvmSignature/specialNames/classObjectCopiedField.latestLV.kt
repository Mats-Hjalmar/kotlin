// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
class C {
    companion object {
        val X = 1
        val `X$1` = 1
    }

    val X = 1
}

/* GENERATED_FIR_TAGS: classDeclaration, companionObject, integerLiteral, objectDeclaration, propertyDeclaration */
