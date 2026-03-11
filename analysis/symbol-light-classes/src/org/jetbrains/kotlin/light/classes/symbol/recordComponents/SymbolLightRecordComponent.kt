/*
 * Copyright 2010-2025 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.light.classes.symbol.recordComponents

import com.intellij.psi.JavaElementVisitor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiExpression
import com.intellij.psi.PsiIdentifier
import com.intellij.psi.PsiModifierList
import com.intellij.psi.PsiRecordComponent
import com.intellij.psi.PsiType
import com.intellij.psi.PsiTypeElement
import com.intellij.psi.PsiVariable
import com.intellij.psi.PsiEllipsisType
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.projectStructure.KaModule
import org.jetbrains.kotlin.analysis.api.symbols.KaBackingFieldSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaKotlinPropertySymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaValueParameterSymbol
import org.jetbrains.kotlin.analysis.api.symbols.pointers.KaSymbolPointer
import org.jetbrains.kotlin.analysis.api.symbols.sourcePsiSafe
import org.jetbrains.kotlin.analysis.api.types.KaTypeMappingMode
import org.jetbrains.kotlin.asJava.classes.cannotModify
import org.jetbrains.kotlin.asJava.classes.lazyPub
import org.jetbrains.kotlin.asJava.elements.KtLightElement
import org.jetbrains.kotlin.asJava.elements.KtLightElementBase
import org.jetbrains.kotlin.asJava.elements.KtLightIdentifier
import org.jetbrains.kotlin.light.classes.symbol.NullabilityAnnotation
import org.jetbrains.kotlin.light.classes.symbol.annotations.EmptyAnnotationsProvider
import org.jetbrains.kotlin.light.classes.symbol.annotations.GranularAnnotationsBox
import org.jetbrains.kotlin.light.classes.symbol.annotations.NullabilityAnnotationsProvider
import org.jetbrains.kotlin.light.classes.symbol.annotations.SymbolAnnotationsProvider
import org.jetbrains.kotlin.light.classes.symbol.annotations.suppressWildcardMode
import org.jetbrains.kotlin.light.classes.symbol.cachedValue
import org.jetbrains.kotlin.light.classes.symbol.classes.SymbolLightClassBase
import org.jetbrains.kotlin.light.classes.symbol.compareSymbolPointers
import org.jetbrains.kotlin.light.classes.symbol.getRequiredNullabilityAnnotation
import org.jetbrains.kotlin.light.classes.symbol.isValid
import org.jetbrains.kotlin.light.classes.symbol.modifierLists.SymbolLightClassModifierList
import org.jetbrains.kotlin.light.classes.symbol.nonExistentType
import org.jetbrains.kotlin.light.classes.symbol.withSymbol
import org.jetbrains.kotlin.psi.KtParameter

internal class SymbolLightRecordComponent(
    parameterSymbol: KaValueParameterSymbol,
    propertySymbol: KaKotlinPropertySymbol,
    parent: PsiElement,
    private val containingClass: SymbolLightClassBase,
) : KtLightElementBase(parent), PsiRecordComponent, KtLightElement<KtParameter, PsiRecordComponent> {
    private val ktModule: KaModule get() = containingClass.ktModule

    private val parameterSymbolPointer: KaSymbolPointer<KaValueParameterSymbol> = parameterSymbol.createPointer()
    private val propertySymbolPointer: KaSymbolPointer<KaKotlinPropertySymbol> = propertySymbol.createPointer()
    private val backingFieldSymbolPointer: KaSymbolPointer<KaBackingFieldSymbol>? = propertySymbol.backingFieldSymbol?.createPointer()

    override val kotlinOrigin: KtParameter? = parameterSymbol.sourcePsiSafe()

    private inline fun <T> withParameterSymbol(crossinline action: KaSession.(KaValueParameterSymbol) -> T): T {
        return parameterSymbolPointer.withSymbol(ktModule, action)
    }

    private inline fun <T> withPropertySymbol(crossinline action: KaSession.(KaKotlinPropertySymbol) -> T): T {
        return propertySymbolPointer.withSymbol(ktModule, action)
    }

    private val _name: String by lazyPub {
        withParameterSymbol { parameterSymbol ->
            parameterSymbol.name.asString()
        }
    }

    private val _type: PsiType by lazyPub {
        val propertyType = withPropertySymbol { propertySymbol ->
            propertySymbol.returnType.asPsiType(
                this@SymbolLightRecordComponent,
                allowErrorTypes = true,
                mode = if (propertySymbol.isVal) KaTypeMappingMode.RETURN_TYPE else KaTypeMappingMode.VALUE_PARAMETER,
                suppressWildcards = suppressWildcardMode(propertySymbol),
                allowNonJvmPlatforms = true,
            )
        }

        if (propertyType != null && !isVarArgs) {
            return@lazyPub propertyType
        }

        withParameterSymbol { parameterSymbol ->
            val componentType = parameterSymbol.returnType.asPsiType(
                this@SymbolLightRecordComponent,
                allowErrorTypes = true,
                mode = KaTypeMappingMode.VALUE_PARAMETER,
                suppressWildcards = suppressWildcardMode(parameterSymbol),
                allowNonJvmPlatforms = true,
            ) ?: return@withParameterSymbol nonExistentType()

            if (parameterSymbol.isVararg) {
                PsiEllipsisType(componentType, componentType.annotationProvider)
            } else {
                componentType
            }
        }
    }

    override fun getModifierList(): PsiModifierList = cachedValue {
        SymbolLightClassModifierList(
            containingDeclaration = this,
            annotationsBox = GranularAnnotationsBox(
                annotationsProvider = backingFieldSymbolPointer?.let { pointer ->
                    SymbolAnnotationsProvider(ktModule = ktModule, annotatedSymbolPointer = pointer)
                } ?: EmptyAnnotationsProvider,
                additionalAnnotationsProvider = NullabilityAnnotationsProvider(::typeNullability),
            ),
        )
    }

    override fun hasModifierProperty(name: String): Boolean = modifierList.hasModifierProperty(name)

    private fun typeNullability(): NullabilityAnnotation = withPropertySymbol { propertySymbol ->
        getRequiredNullabilityAnnotation(propertySymbol.returnType)
    }

    override fun getContainingClass() = containingClass

    override fun getTypeElement(): PsiTypeElement? = null

    override fun getType(): PsiType = _type

    override fun getInitializer(): PsiExpression? = null

    override fun hasInitializer(): Boolean = false

    override fun computeConstantValue(): Any? = null

    override fun getNameIdentifier(): PsiIdentifier = KtLightIdentifier(this, kotlinOrigin)

    override fun getTextOffset(): Int = nameIdentifier.textOffset

    override fun setName(name: String): PsiElement = cannotModify()

    override fun getName(): String = _name

    override fun normalizeDeclaration() {
    }

    override fun accept(visitor: PsiElementVisitor) {
        if (visitor is JavaElementVisitor) {
            visitor.visitRecordComponent(this)
        } else {
            visitor.visitElement(this)
        }
    }

    override fun isVarArgs(): Boolean = withParameterSymbol { parameterSymbol ->
        parameterSymbol.isVararg
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SymbolLightRecordComponent || other.ktModule != ktModule) return false

        if (kotlinOrigin != null || other.kotlinOrigin != null) {
            return kotlinOrigin == other.kotlinOrigin
        }

        return compareSymbolPointers(parameterSymbolPointer, other.parameterSymbolPointer)
    }

    override fun hashCode(): Int = kotlinOrigin?.hashCode() ?: _name.hashCode()

    override fun isValid(): Boolean = super.isValid() && (kotlinOrigin?.isValid ?: parameterSymbolPointer.isValid(ktModule))
}
