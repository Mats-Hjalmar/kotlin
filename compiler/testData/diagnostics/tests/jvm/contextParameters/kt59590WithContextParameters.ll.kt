// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: BACKEND
// DIAGNOSTICS: -CONTEXT_RECEIVERS_DEPRECATED
// WITH_STDLIB
// RENDER_ALL_DIAGNOSTICS_FULL_TEXT
// IGNORE_FIR_DIAGNOSTICS
// IGNORE_ERRORS
// LANGUAGE: +ContextParameters

object O {
    <!CONTEXT_PARAMETERS_WITH_BACKING_FIELD!>context<!>(_: O)
    @JvmField
    val INSTANCE: O? = null
}

/* GENERATED_FIR_TAGS: nullableType, objectDeclaration, propertyDeclaration, propertyDeclarationWithContext */
