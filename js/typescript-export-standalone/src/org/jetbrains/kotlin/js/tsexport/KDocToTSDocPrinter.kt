/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

@file:OptIn(KtNonPublicApi::class, KaNonPublicApi::class, KaContextParameterApi::class)

package org.jetbrains.kotlin.js.tsexport

import org.jetbrains.kotlin.analysis.api.KaContextParameterApi
import org.jetbrains.kotlin.analysis.api.KaNonPublicApi
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.components.findKDoc
import org.jetbrains.kotlin.analysis.api.components.memberScope
import org.jetbrains.kotlin.analysis.api.symbols.KaClassSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaDeclarationSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaPropertySymbol
import org.jetbrains.kotlin.ir.backend.js.tsexport.ExportedAttribute
import org.jetbrains.kotlin.ir.backend.js.tsexport.ExportedClass
import org.jetbrains.kotlin.ir.backend.js.tsexport.ExportedConstructor
import org.jetbrains.kotlin.ir.backend.js.tsexport.ExportedDeclaration
import org.jetbrains.kotlin.ir.backend.js.tsexport.ExportedField
import org.jetbrains.kotlin.ir.backend.js.tsexport.ExportedFunction
import org.jetbrains.kotlin.ir.backend.js.tsexport.ExportedMember
import org.jetbrains.kotlin.ir.backend.js.tsexport.ExportedMemberName
import org.jetbrains.kotlin.ir.backend.js.tsexport.ExportedPropertyGetter
import org.jetbrains.kotlin.kdoc.parser.KDocKnownTag
import org.jetbrains.kotlin.kdoc.psi.impl.KDocSection
import org.jetbrains.kotlin.kdoc.psi.impl.KDocTag
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.psi.KtNonPublicApi
import org.jetbrains.kotlin.utils.addToStdlib.firstIsInstanceOrNull
import org.jetbrains.kotlin.utils.addToStdlib.ifNotEmpty
import org.jetbrains.kotlin.utils.findIsInstanceAnd

@OptIn(KaNonPublicApi::class)
context(_: KaSession)
internal fun <T : ExportedDeclaration> T.addDocumentationAttributes(source: KaDeclarationSymbol?) {
    val kdoc = source?.findKDoc() ?: return

    val isClass = this is ExportedClass
    val sections = mutableListOf<String>()
    val tagsToProcess: MutableList<KDocTag> = kdoc.additionalSections.toMutableList()

    val constructorSections = mutableListOf<String>()
    val parameterSections = mutableMapOf<String, MutableList<String>>()
    val functionSections = mutableMapOf<String, MutableList<String>>()

    while (tagsToProcess.isNotEmpty()) {
        val tag = tagsToProcess.removeAt(0)
        tagsToProcess.addAll(tag.children.filterIsInstance<KDocTag>())

        // Skip such sections, since they will be processed as the children tags
        if (tag.name != null && tag is KDocSection) continue

        val jsDocLines = tag.toJsDocTagLines()

        when (tag.knownTag) {
            // Since the @constructor is simply documenting the primary constructor, it makes sense just to move its documentation to the TypeScript constructor declaration
            KDocKnownTag.CONSTRUCTOR if isClass -> {
                constructorSections.addAll(jsDocLines)
            }

            // Class itself doesn't have any parameters, so the @param on class level is attached to the primary constructor
            KDocKnownTag.PARAM if isClass -> {
                constructorSections.addAll(jsDocLines)
            }

            // We move the documentation to the dedicated property
            KDocKnownTag.PROPERTY if isClass -> {
                val propertyName = tag.getSubjectName()
                val dedicatedProperty = (source as KaClassSymbol).memberScope
                    .run { propertyName?.let { callables(Name.identifier(it)) } }
                    ?.firstIsInstanceOrNull<KaPropertySymbol>()

                if (dedicatedProperty != null) {
                    val getterName = dedicatedProperty.getter?.getJsName()
                    val setterName = dedicatedProperty.setter?.getJsName()

                    if (getterName != null || setterName != null) {
                        getterName?.let {
                            functionSections.getOrPut(it) { mutableListOf() }
                                .addAll(jsDocLines)
                        }
                        setterName?.let {
                            functionSections.getOrPut(it) { mutableListOf() }
                                .addAll(jsDocLines)
                        }
                    } else {
                        parameterSections
                            .getOrPut(dedicatedProperty.getExportedIdentifier()) { mutableListOf() }
                            .addAll(jsDocLines)
                    }
                }
            }

            // Other tags are not required any special treatment
            else -> {
                sections.addAll(jsDocLines)
            }
        }
    }

    if (isClass) {
        constructorSections.ifNotEmpty {
            members.firstIsInstanceOrNull<ExportedConstructor>()
                ?.addToTheFirstLinesOfDocumentation(this)
        }

        for ((name, lines) in functionSections) {
            // TODO: Handle @JsSymbol
            members.findIsInstanceAnd<ExportedFunction> {
                (it.name as? ExportedMemberName.Identifier)?.value == name
            }?.addToTheFirstLinesOfDocumentation(lines)
        }

        for ((name, lines) in parameterSections) {
            for (member in members) {
                if (member !is ExportedMember) continue
                // TODO: Handle @JsSymbol
                if ((member.name as? ExportedMemberName.Identifier)?.value != name) continue
                if (member !is ExportedField && member !is ExportedPropertyGetter) continue

                member.addToTheFirstLinesOfDocumentation(lines)
            }
        }
    }

    sections.ifNotEmpty { addToTheFirstLinesOfDocumentation(this) }
}

private fun ExportedDeclaration.addToTheFirstLinesOfDocumentation(sections: List<String>) {
    val documentationAttributes = attributes.firstIsInstanceOrNull<ExportedAttribute.Documentation>()
        ?: ExportedAttribute.Documentation(mutableListOf()).also { attributes.add(it) }

    documentationAttributes.sections.addAll(0, sections)
}


private fun KDocTag.toJsDocTagLines(): List<String> {
    val subject = getSubjectName()
    val content = getContent().trim().lines()
    val contentFirstLine = content.first()

    val result = mutableListOf<String>()

    // More about the KDoc known tags: https://kotlinlang.org/docs/kotlin-doc.html#block-tags
    // More about the JSDoc known tags: https://jsdoc.app/
    when (knownTag) {
        // Simple mappings
        KDocKnownTag.PARAM -> result.add(if (subject != null) "@param $subject - $contentFirstLine" else "@param $contentFirstLine")
        KDocKnownTag.RETURN -> result.add("@returns $contentFirstLine")
        KDocKnownTag.SEE -> result.add("@see ${subject ?: contentFirstLine}")
        KDocKnownTag.SINCE -> result.add("@since $contentFirstLine")
        KDocKnownTag.AUTHOR -> result.add("@author ${subject ?: contentFirstLine}")
        KDocKnownTag.EXCEPTION, KDocKnownTag.THROWS -> result.add(if (subject != null) "@throws $subject $contentFirstLine" else "@throws $contentFirstLine")
        KDocKnownTag.SUPPRESS -> result.add("@ignore")

        // Special cases

        // Extension receiver is the Kotlin concept, so on the TypeScript level it's just a regular argument
        KDocKnownTag.RECEIVER -> result.add("@param $EXTENSION_RECEIVER_NAME - $contentFirstLine")

        // Since the @constructor is simply documenting the primary constructor, it makes sense just to move its documentation to the TypeScript constructor declaration
        KDocKnownTag.CONSTRUCTOR -> result.add(contentFirstLine)

        // We move the documentation to the dedicated property
        KDocKnownTag.PROPERTY -> result.add(contentFirstLine)

        // Since the samples are referred to Kotlin functions to be inlined, it's not relevant for TypeScript
        // to show the usage of a function in Kotlin
        KDocKnownTag.SAMPLE -> {}

        null -> result.add("${getName()?.let { "@$it " } ?: ""}${subject?.let { "$it - " } ?: ""}$contentFirstLine")
    }

    result.addAll(content.drop(1))

    return result
}
