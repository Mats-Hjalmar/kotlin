/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.codegen.util.inlinecodegen

data class SpecSignature(val parameterGenericIndices: Map<Int, Int>, val returnGenericIndex: Int?) {
    companion object {
        fun decode(str: String): SpecSignature {
            val parameterGenericIndices = HashMap<Int, Int>()
            var returnGenericIndex: Int? = null
            for (line in str.lines()) {
                if (line.isEmpty()) continue
                val eqIdx = line.indexOf('=')
                val key = line.substring(0, eqIdx)
                val value = line.substring(eqIdx + 1).toInt()
                if (key == "ret") {
                    returnGenericIndex = value
                } else {
                    parameterGenericIndices[key.toInt()] = value
                }
            }
            return SpecSignature(parameterGenericIndices, returnGenericIndex)
        }
    }
}
