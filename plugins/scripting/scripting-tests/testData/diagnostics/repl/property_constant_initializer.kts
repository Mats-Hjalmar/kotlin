
// SNIPPET

const val x = 1
val y = <!TYPECHECKER_HAS_RUN_INTO_RECURSIVE_PROBLEM!>x<!> + 1

// SNIPPET

const val z = <!CONST_VAL_WITH_NON_CONST_INITIALIZER!>x + y + 1<!>
