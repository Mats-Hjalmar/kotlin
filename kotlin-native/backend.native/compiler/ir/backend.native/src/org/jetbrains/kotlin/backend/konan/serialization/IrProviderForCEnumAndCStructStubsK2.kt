/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.backend.konan.serialization

import org.jetbrains.kotlin.backend.common.lower.createIrBuilder
import org.jetbrains.kotlin.backend.konan.InteropFqNames
import org.jetbrains.kotlin.backend.konan.ir.BackendNativeSymbols
import org.jetbrains.kotlin.backend.konan.ir.interop.findDeclarationByName
import org.jetbrains.kotlin.backend.konan.ir.interop.irInstanceInitializer
import org.jetbrains.kotlin.backend.konan.ir.superClasses
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.PropertyDescriptor
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irExprBody
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetField
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.addMember
import org.jetbrains.kotlin.ir.declarations.impl.IrFactoryImpl
import org.jetbrains.kotlin.ir.declarations.impl.IrFactoryImpl.createProperty
import org.jetbrains.kotlin.ir.expressions.impl.IrEnumConstructorCallImpl
import org.jetbrains.kotlin.ir.symbols.impl.IrFieldSymbolImpl
import org.jetbrains.kotlin.ir.util.SYNTHETIC_OFFSET
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.hasEqualFqName
import org.jetbrains.kotlin.ir.util.patchDeclarationParents
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.util.withScope
import org.jetbrains.kotlin.psi2ir.generators.GeneratorContext

class IrProviderForCEnumAndCStructStubsK2(
        private val context: GeneratorContext,
        private val symbols: BackendNativeSymbols
) {
    private val irBuiltIns = context.irBuiltIns

    fun generateAdditionalIrForClass(irClass: IrClass): Boolean {
        if (irClass.superClasses.any { it.hasEqualFqName(InteropFqNames.cEnum) }) {
            createEnumPrimaryConstructor(irClass)
            createValueProperty(irClass)
            irClass.patchDeclarationParents()
            return true
        }

        return false
    }

    private fun createEnumPrimaryConstructor(irClass: IrClass) {
        val irConstructor = irClass.primaryConstructor!!
        val enumConstructor = irBuiltIns.enumClass.owner.constructors.single().symbol
        irConstructor.body = irBuiltIns.createIrBuilder(irConstructor.symbol, SYNTHETIC_OFFSET, SYNTHETIC_OFFSET)
                .irBlockBody {
                    +IrEnumConstructorCallImpl(
                            startOffset, endOffset,
                            context.irBuiltIns.unitType,
                            enumConstructor,
                            typeArgumentsCount = 1, // kotlin.Enum<T> has a single type parameter.
                    ).apply {
                        typeArguments[0] = irClass.defaultType
                    }
                    +irInstanceInitializer(irClass.symbol)
                }
        irClass.declarations += irConstructor
    }

    /**
     * Creates `value` property that stores integral value of the enum.
     */
    private fun createValueProperty(irClass: IrClass) {
        val irProperty = irClass.properties.firstOrNull { it.name.asString() == "value" }
                ?: error("No `value` property in ${irClass.name}")
        irProperty.backingField = IrFactoryImpl.createField(
                SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, IrDeclarationOrigin.PROPERTY_BACKING_FIELD,
                irProperty.name, DescriptorVisibilities.PRIVATE, IrFieldSymbolImpl(), irProperty.getter!!.returnType,
                isFinal = true, isStatic = false, isExternal = false
        ).also {
            it.initializer = irBuiltIns.createIrBuilder(it.symbol, SYNTHETIC_OFFSET, SYNTHETIC_OFFSET).run {
                irExprBody(irGet(irClass.primaryConstructor!!.parameters[0]))
            }
        }
        val getter = irProperty.getter!!
        getter.correspondingPropertySymbol = irProperty.symbol
        getter.body = irBuiltIns.createIrBuilder(getter.symbol, SYNTHETIC_OFFSET, SYNTHETIC_OFFSET).irBlockBody {
            +irReturn(
                    irGetField(
                            irGet(getter.dispatchReceiverParameter!!),
                            irProperty.backingField!!
                    )
            )
        }
        irClass.declarations += irProperty
    }
}