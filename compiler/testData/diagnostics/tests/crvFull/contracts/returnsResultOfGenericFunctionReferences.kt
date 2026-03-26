// RUN_PIPELINE_TILL: BACKEND
// WITH_STDLIB
// OPT_IN: kotlin.contracts.ExperimentalContracts

import kotlin.contracts.*

inline fun <T, R> T.myLet(block: (T) -> R): R {
    contract {
        callsInPlace(block, InvocationKind.EXACTLY_ONCE)
        returnsResultOf(block)
    }
    return block(this)
}

@IgnorableReturnValue
fun <T> idIgnorable(x: T): T = x

fun <T> idNonIgnorable(x: T): T = x

fun testGenericReferences(s: String) {
    s.myLet(::idIgnorable)
    s.<!RETURN_VALUE_NOT_USED!>myLet<!>(::idNonIgnorable)
}

/* GENERATED_FIR_TAGS: callableReference, contractCallsEffect, contracts, funWithExtensionReceiver, functionDeclaration,
functionalType, inline, lambdaLiteral, nullableType, thisExpression, typeParameter */
