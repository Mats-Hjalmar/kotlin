/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.analysis.decompiled.light.classes

import com.intellij.psi.*
import com.intellij.psi.impl.PsiVariableEx
import org.jetbrains.kotlin.asJava.classes.cannotModify
import org.jetbrains.kotlin.asJava.elements.KtLightElement
import org.jetbrains.kotlin.asJava.elements.KtLightElementBase
import org.jetbrains.kotlin.asJava.elements.KtLightIdentifier
import org.jetbrains.kotlin.psi.KtParameter

internal class KtLightRecordComponentForDecompiledDeclaration(
    internal val constructorParameter: PsiParameter,
    recordHeader: KtLightRecordHeaderForDecompiledDeclaration,
    internal val containingClass: KtLightClassForDecompiledDeclarationBase,
    override val kotlinOrigin: KtParameter?,
) : KtLightElementBase(parent = recordHeader), PsiRecordComponent, KtLightElement<KtParameter, PsiRecordComponent>, PsiVariableEx {
    override fun hasModifierProperty(name: String): Boolean = modifierList?.hasModifierProperty(name) == true

    override fun getModifierList(): PsiModifierList? = constructorParameter.modifierList

    override fun getContainingClass(): PsiClass = containingClass

    override fun getTypeElement(): PsiTypeElement? = null

    override fun getType(): PsiType = constructorParameter.type

    override fun getInitializer(): PsiExpression? = null

    override fun hasInitializer(): Boolean = false

    override fun computeConstantValue(): Any? = null

    override fun computeConstantValue(visitedVars: MutableSet<PsiVariable>?): Any? = null

    override fun getNameIdentifier(): PsiIdentifier? =
        kotlinOrigin?.let { KtLightIdentifier(lightOwner = this, ktDeclaration = it) } ?: constructorParameter.nameIdentifier

    override fun getTextOffset(): Int = nameIdentifier?.textOffset ?: -1

    override fun setName(name: String): PsiElement = cannotModify()

    override fun getName(): String = kotlinOrigin?.name ?: constructorParameter.name

    override fun normalizeDeclaration() {}

    override fun isVarArgs(): Boolean = false
    override fun copy(): PsiElement = this
    override fun clone(): Any = this

    override fun accept(visitor: PsiElementVisitor) {
        if (visitor is JavaElementVisitor) {
            visitor.visitRecordComponent(this)
        } else {
            visitor.visitElement(this)
        }
    }

    override fun equals(other: Any?): Boolean = other === this ||
            other is KtLightRecordComponentForDecompiledDeclaration &&
            containingClass == other.containingClass &&
            kotlinOrigin == other.kotlinOrigin

    override fun hashCode(): Int = name.hashCode()
}
