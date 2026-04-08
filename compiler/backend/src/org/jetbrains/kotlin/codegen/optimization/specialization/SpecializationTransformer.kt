/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.codegen.optimization.specialization

import org.jetbrains.kotlin.codegen.optimization.transformer.MethodTransformer
import org.jetbrains.kotlin.codegen.util.inlinecodegen.GenericIndex
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.AnnotationNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.analysis.Analyzer
import java.util.TreeSet

class SpecializationTransformer : MethodTransformer() {
    override fun transform(internalClassName: String, methodNode: MethodNode) {
        val specGenericSignature = SpecGenericSignature.forMethodNode(methodNode) ?: return
        val argumentTypes = Type.getArgumentTypes(methodNode.desc)
        val interpreter = SpecializationInterpreter(argumentTypes, specGenericSignature)
        val analyzer = Analyzer(interpreter)
        val frames = analyzer.analyze(internalClassName, methodNode)

        for ((insn, genericIndex) in interpreter.specializedLoadStore) {
            methodNode.instructions.insertBefore(
                insn, MethodInsnNode(
                    Opcodes.INVOKESTATIC,
                    "kotlin/jvm/internal/Intrinsics",
                    "specializedTypeMarker${genericIndex.index}",
                    "()V",
                    false
                )
            )
        }

        val specializedSlotsMap = HashMap<GenericIndex, TreeSet<Int>>()
        for (frame in frames) {
            val frame = frame ?: continue
            for (slot in 0 until frame.locals) {
                frame.getLocal(slot)?.specGenericIndex?.let { genericIndex ->
                    specializedSlotsMap.getOrPut(genericIndex, ::TreeSet).add(slot)
                }
            }
        }
        val specializedSlots = buildList {
            for ((genericIndex, slots) in specializedSlotsMap) {
                add(genericIndex.index)
                add(slots.size)
                for (slot in slots) {
                    add(slot)
                }
            }
        }
        if (methodNode.invisibleAnnotations == null) methodNode.invisibleAnnotations = ArrayList()
        methodNode.invisibleAnnotations.add(
            AnnotationNode("Lkotlin/jvm/JvmSpecializeMetadata;").apply {
                values = listOf("specializedSlots", specializedSlots)
            }
        )
    }
}
