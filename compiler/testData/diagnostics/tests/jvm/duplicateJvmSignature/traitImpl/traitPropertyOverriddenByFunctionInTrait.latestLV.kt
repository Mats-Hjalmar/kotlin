// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
interface T {
    val x: Int
        get() = 1
}

interface C : T {
    fun getX() = 1
}

/* GENERATED_FIR_TAGS: functionDeclaration, getter, integerLiteral, interfaceDeclaration, propertyDeclaration */
