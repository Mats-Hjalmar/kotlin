// RUN_PIPELINE_TILL: FRONTEND
// LANGUAGE: +EagerLambdaAnalysis, +CollectionLiterals, +UnnamedLocalVariables
// WITH_STDLIB

class Z {
    companion object {
        operator fun of(vararg x: () -> Unit): Z = Z()
        inline operator fun of(x: () -> Unit): Z = Z()
    }
}

fun foo(z: Z, a: Any) { }
fun bar(z: Z, a: Any, b: Any) { }

fun cond(): Boolean = true

fun test() {
    var x: Int?
    if (cond()) {
        x = 42
        foo([{ x = null }, {}], <!SMARTCAST_IMPOSSIBLE!>x<!>.plus(42)) // non-inline
    } else {
        // for reference
        x = 42
        foo(Z.of({ x = null }, {}), <!SMARTCAST_IMPOSSIBLE!>x<!>.plus(42))
    }

    var y: Int?
    if (cond()) {
        y = 42
        foo([{ y = null }], <!SMARTCAST_IMPOSSIBLE!>y<!>.plus(42)) // inline
    } else {
        y = 42
        foo(Z.of({ y = null }), <!SMARTCAST_IMPOSSIBLE!>y<!>.plus(42))
    }

    var z: Int?
    if (cond()) {
        z = 42
        val _: Z = [{ z = null }, {}] // non-inline
        <!SMARTCAST_IMPOSSIBLE!>z<!>.plus(42)
    } else {
        z = 42
        val _: Z = Z.of({ z = null }, {})
        <!SMARTCAST_IMPOSSIBLE!>z<!>.plus(42)
    }

    var t: Int?
    if (cond()) {
        t = 42
        val _: Z = [{ t = null }] // inline
        <!SMARTCAST_IMPOSSIBLE!>t<!>.plus(42)
    } else {
        t = 42
        val _: Z = Z.of({ t = null })
        <!SMARTCAST_IMPOSSIBLE!>t<!>.plus(42) // with -EagerLambdaAnalysis, UNSAFE_CALL
    }
}

fun test2() {
    var x: Int? = 42
    if (cond()) {
        bar([{ x = null }, {}], x!!, <!SMARTCAST_IMPOSSIBLE!>x<!>) // non-inline
    } else {
        bar(Z.of({ x = null }, {}), x!!, <!SMARTCAST_IMPOSSIBLE!>x<!>)
    }

    var y: Int? = 42
    if (cond()) {
        bar([{ y = null }], y!!, <!SMARTCAST_IMPOSSIBLE!>y<!>) // inline
    } else {
        bar(Z.of({ y = null }), y!!, <!SMARTCAST_IMPOSSIBLE!>y<!>)
    }

    var z: Int? = 42
    if (cond()) {
        val resZ: Z = [{ z = null }, {}] // non-inline
        bar(resZ, z!!, <!SMARTCAST_IMPOSSIBLE!>z<!>)
    } else {
        val resZ: Z = Z.of({ z = null }, {})
        bar(resZ, z!!, <!SMARTCAST_IMPOSSIBLE!>z<!>)
    }

    var t: Int? = 42
    if (cond()) {
        val resT: Z = [{ t = null }] // inline
        bar(resT, t!!, <!SMARTCAST_IMPOSSIBLE!>t<!>)
    } else {
        val resT: Z = Z.of({ t = null })
        bar(resT, t!!, <!SMARTCAST_IMPOSSIBLE!>t<!>)
    }
}

fun test3() {
    var x: Int? = 42
    if (cond()) {
        bar([{ x = 42 }, {}], x!!, <!SMARTCAST_IMPOSSIBLE!>x<!>) // non-inline
    } else {
        bar(Z.of({ x = 42 }, {}), x!!, <!SMARTCAST_IMPOSSIBLE!>x<!>)
    }

    var y: Int? = 42
    if (cond()) {
        bar([{ y = 42 }], y!!, <!SMARTCAST_IMPOSSIBLE!>y<!>) // inline
    } else {
        bar(Z.of({ y = 42 }), y!!, <!SMARTCAST_IMPOSSIBLE!>y<!>)
    }

    var z: Int? = 42
    if (cond()) {
        val resZ: Z = [{ z = 42 }, {}] // non-inline
        bar(resZ, z!!, z)
    } else {
        val resZ: Z = Z.of({ z = 42 }, {})
        bar(resZ, z!!, z)
    }

    var t: Int? = 42
    if (cond()) {
        val resT: Z = [{ t = 42 }] // inline
        bar(resT, t!!, t)
    } else {
        val resT: Z = Z.of({ t = 42 })
        bar(resT, t!!, t)
    }
}

/* GENERATED_FIR_TAGS: assignment, classDeclaration, functionDeclaration, functionalType, inline, integerLiteral,
lambdaLiteral, localProperty, nullableType, operator, propertyDeclaration, smartcast, vararg */
