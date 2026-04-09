// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
open class B {
    fun getX() = 1
}

class C : B() {
    val x: Int = 1
}

/* GENERATED_FIR_TAGS: classDeclaration, functionDeclaration, integerLiteral, propertyDeclaration */
