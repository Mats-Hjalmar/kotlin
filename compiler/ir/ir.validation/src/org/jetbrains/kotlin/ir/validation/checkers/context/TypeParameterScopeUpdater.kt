/*
 * Copyright 2010-2024 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.ir.validation.checkers.context

import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrTypeParametersContainer

object TypeParameterScopeUpdater : ContextUpdater {
    override fun runInNewContext(
        context: CheckerContext,
        element: IrElement,
        block: () -> Unit,
    ) {
        when (element) {
            is IrProperty -> {
                element.getter?.let { context.withTypeParametersInScope(it, block) }
                element.setter?.let { setter ->
                    setter.typeParameters.forEach { context.typeParameterScopeStack.addToCurrentScope(it.symbol) }
                }
            }
            is IrTypeParametersContainer -> context.withTypeParametersInScope(element, block)
            else -> block()

        }
    }
}
