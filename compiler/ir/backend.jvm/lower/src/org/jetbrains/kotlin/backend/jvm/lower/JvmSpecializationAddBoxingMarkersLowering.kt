/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.backend.jvm.lower

import org.jetbrains.kotlin.backend.common.ClassLoweringPass
import org.jetbrains.kotlin.backend.common.IrElementTransformerVoidWithContext
import org.jetbrains.kotlin.backend.jvm.JvmBackendContext
import org.jetbrains.kotlin.backend.jvm.ir.createJvmIrBuilder
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.builders.at
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.util.isJvmSpecializedGeneric
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid

class JvmSpecializationAddBoxingMarkersLowering(val context: JvmBackendContext) :
    ClassLoweringPass,
    IrElementTransformerVoidWithContext() {

    override fun lower(irClass: IrClass) {
//        println("lower: " + irClass.dump())
        irClass.transformChildrenVoid(this)
//        println("after: " + irClass.dump())
    }

    override fun visitGetValue(expression: IrGetValue): IrExpression {
        if (expression.symbol.owner is IrValueParameter && expression.type.isJvmSpecializedGeneric) {
            context.createJvmIrBuilder(currentScope!!, expression).run {
                val boxMarkerCall = at(UNDEFINED_OFFSET, UNDEFINED_OFFSET).run {
                    irCall(backendContext.symbols.jvmBoxMarkerIntrinsic, expression.type).apply {
                        typeArguments[0] = expression.type
                        arguments[0] = expression
                    }
                }
                return boxMarkerCall
            }
        }
        return super.visitGetValue(expression)
    }

    override fun visitReturn(expression: IrReturn): IrExpression {
        expression.transformChildrenVoid(this)
        if (expression.returnTargetSymbol.owner !is IrSimpleFunction) return expression
        val value = expression.value
        if (!value.type.isJvmSpecializedGeneric) return expression

        context.createJvmIrBuilder(currentScope!!, expression).run {
            val unboxMarkerCall = at(UNDEFINED_OFFSET, UNDEFINED_OFFSET).run {
                irCall(backendContext.symbols.jvmUnboxMarkerIntrinsic, value.type).apply {
                    typeArguments[0] = value.type
                    arguments[0] = value
                }
            }
            val returnExpression = at(UNDEFINED_OFFSET, UNDEFINED_OFFSET).run {
                irReturn(unboxMarkerCall)
            }
            return returnExpression
        }
    }
}
