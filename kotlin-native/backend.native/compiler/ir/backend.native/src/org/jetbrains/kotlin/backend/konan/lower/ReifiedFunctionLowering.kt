/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.backend.konan.lower

import org.jetbrains.kotlin.backend.common.FileLoweringPass
import org.jetbrains.kotlin.backend.common.lower.createIrBuilder
import org.jetbrains.kotlin.backend.konan.Context
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.util.fqNameForIrSerialization
import org.jetbrains.kotlin.ir.util.toIrConst
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid

internal class ReifiedFunctionLowering(private val backendContext: Context) : FileLoweringPass, IrElementTransformerVoid() {
    companion object {
        val IrSimpleFunction.isReifiedInline: Boolean
            get() = isInline && typeParameters.any { it.isReified }
    }

    override fun lower(irFile: IrFile) {
        irFile.transformChildrenVoid()
    }

    override fun visitSimpleFunction(declaration: IrSimpleFunction): IrStatement {
        if (!declaration.isReifiedInline) return visitDeclaration(declaration)
        backendContext.createIrBuilder(backendContext.symbols.throwIllegalStateExceptionWithMessage).run {
            declaration.body = context.irFactory.createExpressionBody(
                    declaration.body?.startOffset ?: UNDEFINED_OFFSET,
                    declaration.body?.endOffset ?: UNDEFINED_OFFSET,
                    irCall(backendContext.symbols.throwIllegalStateExceptionWithMessage.owner).apply {
                        arguments[0] = "unsupported call of reified inlined function `${declaration.fqNameForIrSerialization}`"
                                .toIrConst(backendContext.irBuiltIns.stringType)
                    }
            )
        }
        return declaration
    }
}