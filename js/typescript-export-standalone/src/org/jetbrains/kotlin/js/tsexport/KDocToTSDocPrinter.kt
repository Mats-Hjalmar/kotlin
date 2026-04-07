/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

@file:OptIn(KtNonPublicApi::class)

package org.jetbrains.kotlin.js.tsexport

import org.jetbrains.kotlin.kdoc.psi.api.KDocCommentDescriptor
import org.jetbrains.kotlin.kdoc.psi.impl.KDocTag
import org.jetbrains.kotlin.psi.KtNonPublicApi

internal fun KDocCommentDescriptor.toTSDocSections(): List<String> {
    val sections = mutableListOf<String>()
    val tagsToProcess: MutableList<KDocTag> = additionalSections.toMutableList()

    while (tagsToProcess.isNotEmpty()) {
        val tag = tagsToProcess.removeAt(0)
        val tagName = tag.getName()
        val subject = tag.getSubjectName()
        val content = tag.getContent().trim().lines()
        val contentFirstLine = content.first()

        when (tagName) {
            "param" -> sections.add(if (subject != null) "@param $subject - $contentFirstLine" else "@param $contentFirstLine")
            "return", "returns" -> sections.add("@returns $content")
            "throws", "exception" -> sections.add(if (subject != null) "@throws $subject $contentFirstLine" else "@throws $contentFirstLine")
            "see" -> sections.add("@see ${subject ?: contentFirstLine}")
            "since" -> sections.add("@since $contentFirstLine")
            "deprecated" -> sections.add("@deprecated $contentFirstLine")
            "property" -> if (subject != null) sections.add("@param $subject - $contentFirstLine")
            else -> sections.add("${tagName?.let { "@$it " } ?: ""}${subject?.let { "$it - " } ?: ""}$contentFirstLine")
        }

        content.drop(1).forEach(sections::add)

        tagsToProcess.addAll(tag.children.filterIsInstance<KDocTag>())
    }

    return sections
}
