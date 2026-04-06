// RUN_PIPELINE_TILL: FRONTEND
// LANGUAGE: +CollectionLiterals
// WITH_STDLIB

enum class E(val previous: E? = null) {
    X,
    Y(X),
    Z(<!UNINITIALIZED_ENUM_COMPANION!>[]<!>),
    T(<!UNINITIALIZED_ENUM_COMPANION!>[X, Y]<!>),
    S(<!UNINITIALIZED_ENUM_COMPANION!>run<!> { <!UNINITIALIZED_ENUM_COMPANION!>[Z]<!> }),
    ; // UNINITIALIZED_ENUM_COMPANION ?

    companion object {
        operator fun of(vararg e: E): E = X
    }
}

/* GENERATED_FIR_TAGS: companionObject, enumDeclaration, enumEntry, functionDeclaration, nullableType, objectDeclaration,
operator, primaryConstructor, propertyDeclaration, vararg */
