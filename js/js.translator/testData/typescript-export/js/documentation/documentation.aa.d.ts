declare namespace JS_TESTS {
    type Nullable<T> = T | null | undefined
    function KtSingleton<T>(): T & (abstract new() => any);

     /**
     * A simple exported function with just a description.
     */
    function simpleDescription(): string;
     /**
     * Adds two numbers.
     * @param a - The first number
     * @param b - The second number
     * @returns [The sum]
     */
    function add(a: number, b: number): number;
     /**
     * Divides two numbers.
     * @param dividend - The dividend
     * @param divisor - The divisor
     * @returns [The result]
     * @throws ArithmeticException if divisor is zero
     */
    function divide(dividend: number, divisor: number): number;
     /**
     * Parses a string to integer.
     * @param value - The string value
     * @returns [The parsed integer]
     * @throws NumberFormatException if not a valid integer
     */
    function parseIntValue(value: string): number;
     /**
     * Gets absolute value.
     * @param value - Input number
     * @returns [The absolute value]
     */
    function absolute(value: number): number;
     /**
     * Legacy addition function.
     * @see add
     * @since 1.0.0
     */
    function legacyAdd(a: number, b: number): number;
     /**
     * Old function.
     * @deprecated Use newFunction instead
     */
    function oldFunction(): void;
     /**
     * A function with a multiline description.
     *
     * This demonstrates how multiline KDoc descriptions
     * are translated into TSDoc format.
     * @param input - The input string
     * @returns [The processed result]
     */
    function processText(input: string): string;
     /**
     * Finds the first matching element.
     * @param predicate - The matching condition
     * @returns [The first match or null]
     * @throws IllegalArgumentException if list is empty
     * @see MathUtils
     * @since 1.5.0
     */
    function findFirst(predicate: (p0: number) => boolean): Nullable<number>;
    function box(): string;
     /**
     * Represents a user.
     * @param name - The user's name
     * @param age - The user's age
     * @param name - The user's name
     * @param age - The user's age
     */
    class User {
        constructor(name: string, age: number);
        get name(): string;
        get age(): number;
    }
    namespace User {
        /** @deprecated $metadata$ is used for internal purposes, please don't use it in your code, because it can be removed at any moment */
        namespace $metadata$ {
            const constructor: abstract new () => User;
        }
    }
     /**
     * A shape abstraction.
     */
    interface Shape {
         /**
         * Computes the area.
         * @returns [The area as a double]
         */
        area(): number;
        readonly __doNotUseOrImplementIt: {
            readonly Shape: unique symbol;
        };
    }
     /**
     * Math utility singleton.
     * @since 2.0.0
     */
    abstract class MathUtils extends KtSingleton<MathUtils.$metadata$.constructor>() {
        private constructor();
    }
    namespace MathUtils {
        /** @deprecated $metadata$ is used for internal purposes, please don't use it in your code, because it can be removed at any moment */
        namespace $metadata$ {
            abstract class constructor {
                 /**
                 * Computes circle circumference.
                 * @param radius - The circle radius
                 * @returns [The circumference]
                 */
                circumference(radius: number): number;
                 /**
                 * The value of PI.
                 */
                get PI(): number;
                private constructor();
            }
        }
    }
}
