/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.codegen.util.inlinecodegen

import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.signature.SignatureReader
import org.jetbrains.org.objectweb.asm.signature.SignatureVisitor

data class MethodSignature(
    val parameterMapping: List<GenericIndex?>,
    val returnGeneric: GenericIndex?,
    val typeParameterNames: List<String>,
) {
    companion object {
        fun parse(signature: String): MethodSignature {
            val typeParameterNames = mutableListOf<String>()

            fun topLevelTypeVarVisitor(set: (GenericIndex?) -> Unit) = object : SignatureVisitor(Opcodes.ASM9) {
                private var topLevelSeen = false

                override fun visitTypeVariable(name: String) {
                    if (!topLevelSeen) {
                        topLevelSeen = true
                        set(typeParameterNames.indexOf(name).takeIf { it >= 0 }?.let { GenericIndex(it) })
                    }
                }

                override fun visitBaseType(descriptor: Char) {
                    topLevelSeen = true
                }

                override fun visitClassType(name: String) {
                    topLevelSeen = true
                }

                override fun visitArrayType(): SignatureVisitor {
                    topLevelSeen = true
                    return object : SignatureVisitor(Opcodes.ASM9) {}
                }
            }

            val visitor = object : SignatureVisitor(Opcodes.ASM9) {
                val parameterMapping = mutableListOf<GenericIndex?>()
                var returnGeneric: GenericIndex? = null

                override fun visitFormalTypeParameter(name: String) {
                    typeParameterNames += name
                }

                override fun visitParameterType(): SignatureVisitor {
                    return topLevelTypeVarVisitor { parameterMapping.add(it) }
                }

                override fun visitReturnType(): SignatureVisitor {
                    return topLevelTypeVarVisitor { g -> returnGeneric = g }
                }
            }

            SignatureReader(signature).accept(visitor)

            return MethodSignature(visitor.parameterMapping, visitor.returnGeneric, typeParameterNames)
        }
    }
}