/*
 * Copyright 2010-2019 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.gradle.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import org.jetbrains.kotlin.gradle.InternalKotlinGradlePluginApi

/**
 * Task to clean all old unused loaded files from [storeProvider].
 */
@DisableCachingByDefault
@Deprecated("Scheduled for removal in Kotlin 2.4", level = DeprecationLevel.ERROR)
open class CleanDataTask : DefaultTask() {

    @Suppress("unused")
    @TaskAction
    fun exec() {
        throw UnsupportedOperationException(deprecationMessage(path))
    }

    companion object {
        const val NAME_SUFFIX: String = "KotlinClean"

        @InternalKotlinGradlePluginApi
        fun deprecationMessage(taskPath: String) = "The task '$taskPath' is deprecated. Scheduled for removal in Kotlin 2.4."
    }

}