/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.codegen.util.inlinecodegen

import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.IntInsnNode
import org.jetbrains.org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.jetbrains.org.objectweb.asm.tree.LdcInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode

val InvokeDynamicInsnNode.isSpecBootstrapCall: Boolean
    get() = this.bsm.owner == "kotlin/jvm/specialization/BootstrapMethods" &&
            this.bsm.name == "bootstrapSpecializedGeneric"

// See InstructionAdapter
//
// public void iconst(final int cst) {
//     if (cst >= -1 && cst <= 5) {
//         mv.visitInsn(Opcodes.ICONST_0 + cst);
//     } else if (cst >= Byte.MIN_VALUE && cst <= Byte.MAX_VALUE) {
//         mv.visitIntInsn(Opcodes.BIPUSH, cst);
//     } else if (cst >= Short.MIN_VALUE && cst <= Short.MAX_VALUE) {
//         mv.visitIntInsn(Opcodes.SIPUSH, cst);
//     } else {
//         mv.visitLdcInsn(new Integer(cst));
//     }
// }
val AbstractInsnNode.intConstant: Int?
    get() = when (opcode) {
        in Opcodes.ICONST_M1..Opcodes.ICONST_5 -> opcode - Opcodes.ICONST_0
        Opcodes.BIPUSH, Opcodes.SIPUSH -> (this as IntInsnNode).operand
        Opcodes.LDC -> (this as LdcInsnNode).cst as? Int
        else -> null
    }

val MethodInsnNode.reifiedOperationKind: ReifiedOperationKind?
    get() = previous?.previous?.intConstant?.let { ReifiedOperationKind.entries.getOrNull(it) }

val MethodInsnNode.reificationArgument: ReificationArgument?
    get() {
        val prev = previous!!

        val reificationArgumentRaw = when (prev.opcode) {
            Opcodes.LDC -> (prev as LdcInsnNode).cst as String
            else -> return null
        }

        val arrayDepth = reificationArgumentRaw.indexOfFirst { it != '[' }
        val parameterName = reificationArgumentRaw.substring(arrayDepth).removeSuffix("?")
        val nullable = reificationArgumentRaw.endsWith('?')

        return ReificationArgument(parameterName, nullable, arrayDepth)
    }
