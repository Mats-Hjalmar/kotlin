/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.codegen.optimization.specialization

import org.jetbrains.kotlin.codegen.util.inlinecodegen.GenericIndex
import org.jetbrains.org.objectweb.asm.TypeReference
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.kotlin.codegen.util.inlinecodegen.MethodSignature
import kotlin.collections.ifEmpty

internal data class SpecGenericSignature(
    val parameterMapping: List<GenericIndex?>, // parameter index -> generic index
    val returnGeneric: GenericIndex?,
    val typeParameterNames: List<String>,
) {
    companion object {
        fun forMethodNode(methodNode: MethodNode): SpecGenericSignature? {
            val genericTypeParametersIndices =
                (methodNode.visibleTypeAnnotations ?: return null)
                    .filter { it.desc == "Lkotlin/jvm/JvmSpecialize;" }
                    .map { GenericIndex(TypeReference(it.typeRef).typeParameterIndex) }
                    .toSet()
                    .ifEmpty { return null }

            val signatureMap = MethodSignature.parse(methodNode.signature ?: error("specialized function must have a signature"))

            return SpecGenericSignature(
                signatureMap.parameterMapping.map { it.takeIf { generic -> genericTypeParametersIndices.contains(generic) } },
                signatureMap.returnGeneric?.takeIf { genericTypeParametersIndices.contains(it) },
                signatureMap.typeParameterNames,
            )
        }
    }
}
