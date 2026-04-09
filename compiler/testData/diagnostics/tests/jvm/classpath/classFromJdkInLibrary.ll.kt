// LL_FIR_DIVERGENCE
// backend diagnostics are not reported in AA tests
// LL_FIR_DIVERGENCE
// LATEST_LV_DIFFERENCE
// RUN_PIPELINE_TILL: FRONTEND
// MODULE: library
// FILE: java/util/Date.java
package java.util;

public class Date {
    public static void methodWhichDoesNotExistInJdk() {}
}

// MODULE: main(library)
// FILE: source.kt
import java.util.Date

fun foo() {
    Date.methodWhichDoesNotExistInJdk()
}

/* GENERATED_FIR_TAGS: functionDeclaration */
