/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.codegen.optimization.specialization

import org.jetbrains.kotlin.codegen.optimization.common.FastMethodAnalyzer
import org.jetbrains.kotlin.codegen.optimization.transformer.MethodTransformer
import org.jetbrains.kotlin.codegen.util.inlinecodegen.LightIrType
import org.jetbrains.kotlin.codegen.util.inlinecodegen.SpecSignature
import org.jetbrains.kotlin.codegen.util.inlinecodegen.SpecializedTypeAbi
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.InsnList
import org.jetbrains.org.objectweb.asm.tree.InsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.analysis.Frame
import org.jetbrains.org.objectweb.asm.tree.analysis.SourceValue

class AdjustSpecializedCallsMethodTransformer : MethodTransformer() {
    override fun transform(internalClassName: String, node: MethodNode) {
        val specGenericSignature = SpecGenericSignature.forMethodNode(node)
        val interpreter = AdjustSpecializedCallsInterpreter()
        val analyzer = FastMethodAnalyzer<SourceValue>(
            internalClassName, node, interpreter, pruneExceptionEdges = false
        ) { nLocals, nStack -> Frame(nLocals, nStack) }
        analyzer.analyze()

        for (specCall in interpreter.specializedCalls) {
            adjustSpecializedCall(node.instructions, specCall, specGenericSignature)
        }
    }
}

private fun adjustSpecializedCall(instructions: InsnList, specCall: SpecializedCall, specGenericSignature: SpecGenericSignature?) {
    val specSignature = SpecSignature.decode(specCall.insn.bsmArgs[2] as String)
    val specializedTypeParameters = LightIrType.decodeTypeParameters(specCall.insn.bsmArgs[3] as String)
    var newReturnType = Type.getReturnType(specCall.insn.desc)
    val newDescArgs = Type.getArgumentTypes(specCall.insn.desc)

    for ((argI, argGenericIdx) in specSignature.parameterGenericIndices) {
        val typeParameter = specializedTypeParameters[argGenericIdx] ?: continue
        when (val classifier = typeParameter.classifier) {
            is LightIrType.Classifier.Clazz -> {
                val specType = SpecializedTypeAbi.fromLightIrType(typeParameter) ?: continue
                newDescArgs[argI] = Type.getType(specType.reprDesc)
                for (insn in specCall.args[argI].insns) {
                    val placeholder = InsnNode(Opcodes.NOP)
                    instructions.insert(insn, placeholder)
                    specType.genUnbox(instructions, placeholder)
                }
            }
            is LightIrType.Classifier.TypeParameter -> {
                if (!classifier.specialized) continue
                val genericIndex = specGenericSignature?.typeParameterNames?.indexOf(classifier.name) ?: continue
                for (insn in specCall.args[argI].insns) {
                    instructions.insert(
                        insn, MethodInsnNode(
                            Opcodes.INVOKESTATIC,
                            "kotlin/jvm/internal/Intrinsics",
                            "unboxMarker$genericIndex",
                            "(Ljava/lang/Object;)Lkotlin/jvm/internal/SpecBoxedDecoy${genericIndex};",
                            false,
                        )
                    )
                }
            }
        }
    }

    specSignature.returnGenericIndex?.let { specializedTypeParameters[it] }?.let { typeParameter ->
        when (val classifier = typeParameter.classifier) {
            is LightIrType.Classifier.Clazz -> {
                SpecializedTypeAbi.fromLightIrType(typeParameter)?.let { specType ->
                    newReturnType = Type.getType(specType.reprDesc)
                    val placeholder = InsnNode(Opcodes.NOP)
                    instructions.insert(specCall.insn, placeholder)
                    specType.genBox(instructions, placeholder)
                }
            }
            is LightIrType.Classifier.TypeParameter -> {
                if (classifier.specialized) {
                    specGenericSignature?.typeParameterNames?.indexOf(classifier.name)?.let { genericIndex ->
                        instructions.insert(
                            specCall.insn, MethodInsnNode(
                                Opcodes.INVOKESTATIC,
                                "kotlin/jvm/internal/Intrinsics",
                                "boxMarker$genericIndex",
                                "(Ljava/lang/Object;)Lkotlin/jvm/internal/SpecBoxedDecoy${genericIndex};",
                                false,
                            )
                        )
                    }
                }
            }
        }

    }

    specCall.insn.desc = Type.getMethodType(newReturnType, *newDescArgs).descriptor
}
