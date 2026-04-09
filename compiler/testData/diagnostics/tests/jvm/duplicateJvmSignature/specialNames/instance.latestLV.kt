// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
object O {
    val INSTANCE: O = null!!
}

object O2 {
    lateinit var INSTANCE: O2
}

/* GENERATED_FIR_TAGS: checkNotNullCall, lateinit, objectDeclaration, propertyDeclaration */
