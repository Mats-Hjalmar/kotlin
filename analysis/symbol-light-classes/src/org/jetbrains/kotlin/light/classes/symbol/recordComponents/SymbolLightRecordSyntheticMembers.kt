/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.light.classes.symbol.recordComponents

import com.intellij.psi.PsiField
import com.intellij.psi.PsiMethod
import com.intellij.psi.PsiRecordComponent
import com.intellij.psi.impl.light.LightRecordCanonicalConstructor
import com.intellij.psi.impl.light.LightRecordField
import com.intellij.psi.impl.light.LightRecordMethod
import org.jetbrains.kotlin.analysis.api.symbols.KaConstructorSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaPropertyGetterSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaPropertySymbol
import org.jetbrains.kotlin.asJava.classes.METHOD_INDEX_BASE
import org.jetbrains.kotlin.light.classes.symbol.classes.SymbolLightClassBase
import java.util.BitSet

internal fun SymbolLightClassBase.findRecordComponent(componentName: String): PsiRecordComponent? {
    if (!isRecord) return null
    return recordComponents.firstOrNull { it.name == componentName }
}

internal fun wrapRecordFieldIfNeeded(
    prototype: PsiField,
    lightClass: SymbolLightClassBase,
    property: KaPropertySymbol,
    isStatic: Boolean,
): PsiField {
    if (!lightClass.isRecord || isStatic || !property.isFromPrimaryConstructor) return prototype

    val component = lightClass.findRecordComponent(property.name.asString()) ?: return prototype
    return LightRecordField(prototype.manager, prototype, lightClass, component)
}

internal fun wrapRecordAccessorIfNeeded(
    prototype: PsiMethod,
    lightClass: SymbolLightClassBase,
    property: KaPropertySymbol,
    isGetter: Boolean,
    isJvmExposedBoxed: Boolean,
): PsiMethod {
    if (!lightClass.isRecord || !isGetter || isJvmExposedBoxed || !property.isFromPrimaryConstructor) return prototype

    val component = lightClass.findRecordComponent(property.name.asString()) ?: return prototype
    return LightRecordMethod(prototype.manager, prototype, lightClass, component)
}

internal fun wrapRecordCanonicalConstructorIfNeeded(
    prototype: PsiMethod,
    lightClass: SymbolLightClassBase,
    constructor: KaConstructorSymbol,
    methodIndex: Int,
    valueParameterPickMask: BitSet?,
    isJvmExposedBoxed: Boolean,
): PsiMethod {
    if (!lightClass.isRecord || !constructor.isPrimary || methodIndex != METHOD_INDEX_BASE || valueParameterPickMask != null || isJvmExposedBoxed) {
        return prototype
    }

    return LightRecordCanonicalConstructor(prototype, lightClass)
}
