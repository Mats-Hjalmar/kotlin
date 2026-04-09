// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// WITH_STDLIB
// RENDER_ALL_DIAGNOSTICS_FULL_TEXT

object O {
    @JvmField
    val INSTANCE: O? = null
}

/* GENERATED_FIR_TAGS: nullableType, objectDeclaration, propertyDeclaration */
