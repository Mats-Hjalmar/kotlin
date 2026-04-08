/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package kotlin.jvm.specialization

import org.jetbrains.kotlin.codegen.util.inlinecodegen.ReifiedOperationKind
import org.jetbrains.kotlin.codegen.util.inlinecodegen.MethodSignature
import org.jetbrains.kotlin.codegen.util.inlinecodegen.SpecializedTypeAbi
import org.jetbrains.kotlin.codegen.util.inlinecodegen.reificationArgument
import org.jetbrains.kotlin.codegen.util.inlinecodegen.reifiedOperationKind
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.InsnList
import org.jetbrains.org.objectweb.asm.tree.LdcInsnNode
import org.jetbrains.org.objectweb.asm.tree.TypeInsnNode
import org.jetbrains.org.objectweb.asm.tree.InsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode

internal fun reify(
    instructions: InsnList,
    markerInsn: MethodInsnNode,
    methodSignature: MethodSignature,
    specializedTypeParameters: Map<Int, SpecializedTypeAbi>
) {
    val prev = markerInsn.previous ?: error("no previous instruction")
    val prev2 = prev.previous ?: error("no previous instruction")

    val operationKind = markerInsn.reifiedOperationKind ?: error("invalid reified operation kind")
    val reificationArgument = markerInsn.reificationArgument ?: error("invalid reification argument")

    val typeParameterIndex = methodSignature.typeParameterNames.indexOf(reificationArgument.parameterName).takeIf { it != -1 }
        ?: error("type parameter name not found in generic signature: ${reificationArgument.parameterName}")
    val typeParameterValue = specializedTypeParameters[typeParameterIndex]
        ?: error("reified type parameter must be specialized: ${reificationArgument.parameterName}")

    //val reifiedTypeParameterValue = typeParameterValue.reify(reificationArgument)

    instructions.set(markerInsn.next!!, InsnNode(Opcodes.NOP))
    instructions.set(prev, InsnNode(Opcodes.NOP))
    instructions.set(prev2, InsnNode(Opcodes.NOP))

    when (operationKind) {
        ReifiedOperationKind.NEW_ARRAY -> TODO()
        ReifiedOperationKind.AS -> TODO()
        ReifiedOperationKind.SAFE_AS -> TODO()
        ReifiedOperationKind.IS -> processIs(instructions, markerInsn, typeParameterValue)
        ReifiedOperationKind.JAVA_CLASS -> instructions.set(markerInsn, LdcInsnNode(Type.getObjectType(typeParameterValue.boxedInternalName)))
        ReifiedOperationKind.ENUM_REIFIED -> TODO()
        ReifiedOperationKind.TYPE_OF -> TODO()
        ReifiedOperationKind.CATCH -> TODO()
    }
}

private fun processIs(
    instructions: InsnList,
    insn: MethodInsnNode,
    typeParameterValue: SpecializedTypeAbi,
) {
//    if (reificationArgument.arrayDepth != 0) TODO("reification of arrays")
//    if (reificationArgument.nullable) TODO("reification of nullable types")
    instructions.set(insn, TypeInsnNode(Opcodes.INSTANCEOF, typeParameterValue.boxedInternalName))
//    if (stubInstanceOf !is TypeInsnNode) return false
//
//    val newMethodNode = MethodNode(Opcodes.API_VERSION)
//    generateIsCheck(InstructionAdapter(newMethodNode), intrinsicsSupport.toKotlinType(type), asmType)
//
//    instructions.insert(insn, newMethodNode.instructions)
//    instructions.remove(stubInstanceOf)
//
//    // TODO: refine max stack calculation (it's not always as big as +2)
//    maxStackSize = max(maxStackSize, 2)
//    return true
}
