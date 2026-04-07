// CHECK_TYPESCRIPT_DECLARATIONS
// SKIP_NODE_JS
// INFER_MAIN_MODULE
// LANGUAGE: +ExportKDocDocumentationToKlib

// MODULE: JS_TESTS
// FILE: test.kt

/**
 * A simple exported function with just a description.
 */
@JsExport
fun simpleDescription(): String = TODO()

/**
 * Adds two numbers.
 * @param a The first number
 * @param b The second number
 * @returns The sum
 */
@JsExport
fun add(a: Int, b: Int): Int = TODO()

/**
 * Divides two numbers.
 * @param dividend The dividend
 * @param divisor The divisor
 * @returns The result
 * @throws ArithmeticException if divisor is zero
 */
@JsExport
fun divide(dividend: Double, divisor: Double): Double = TODO()

/**
 * Parses a string to integer.
 * @param value The string value
 * @returns The parsed integer
 * @exception NumberFormatException if not a valid integer
 */
@JsExport
fun parseIntValue(value: String): Int = TODO()

/**
 * Gets absolute value.
 * @param value Input number
 * @return The absolute value
 */
@JsExport
fun absolute(value: Int): Int = TODO()

/**
 * Legacy addition function.
 * @see add for the recommended approach
 * @since 1.0.0
 */
@JsExport
fun legacyAdd(a: Int, b: Int): Int = TODO()

/**
 * Old function.
 * @deprecated Use newFunction instead
 */
@JsExport
fun oldFunction(): Unit = TODO()

/**
 * A function with a multiline description.
 *
 * This demonstrates how multiline KDoc descriptions
 * are translated into TSDoc format.
 * @param input The input string
 * @returns The processed result
 */
@JsExport
fun processText(input: String): String = TODO()


/**
 * Represents a user.
 * @property name The user's name
 * @property age The user's age
 */
@JsExport
class User(val name: String, val age: Int)

/**
 * A shape abstraction.
 */
@JsExport
interface Shape {
    /**
     * Computes the area.
     * @returns The area as a double
     */
    fun area(): Double
}

/**
 * Math utility singleton.
 * @since 2.0.0
 */
@JsExport
object MathUtils {
    /**
     * The value of PI.
     */
    val PI: Double = TODO()

    /**
     * Computes circle circumference.
     * @param radius The circle radius
     * @returns The circumference
     */
    fun circumference(radius: Double): Double = TODO()
}

/**
 * Finds the first matching element.
 * @param predicate The matching condition
 * @returns The first match or null
 * @throws IllegalArgumentException if list is empty
 * @see MathUtils for utility reference
 * @since 1.5.0
 */
@JsExport
fun findFirst(predicate: (Int) -> Boolean): Int? = TODO()

@JsExport
fun box(): String = "OK"
