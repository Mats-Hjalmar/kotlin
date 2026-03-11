import org.gradle.api.Project
import org.gradle.api.provider.*
import org.gradle.api.tasks.testing.Test
import org.intellij.lang.annotations.Language
import org.jetbrains.kotlin.systemTest.*
import org.jetbrains.kotlin.systemTest.gradle.affectedTestSystemsService
import org.jetbrains.kotlin.systemTest.gradle.testSystem
import org.jetbrains.kotlin.testFederation.SYSTEM_TEST_AFFECTED_ENV_KEY
import org.jetbrains.kotlin.testFederation.SYSTEM_TEST_FEDERATION_ENABLED_KEY
import org.jetbrains.kotlin.testFederation.SYSTEM_TEST_SMOKE_TEST_FQN_PATTERN
import org.jetbrains.kotlin.testFederation.SYSTEM_TEST_SMOKE_TEST_FQN_PATTERN_ENV_KEY
import org.jetbrains.kotlin.testFederation.SystemTestMode
import org.jetbrains.kotlin.testFederation.TestSystem
import org.jetbrains.kotlin.testFederation.currentSystemTestFederationEnabledOrNull

/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

val Project.systemTestMode: Provider<SystemTestMode>
    get() {
        val myTestSystem = project.testSystem
        return project.affectedTestSystems.map { affectedTestSystems ->
            if (myTestSystem in affectedTestSystems) {
                SystemTestMode.Full
            } else SystemTestMode.Smoke
        }

    }

val Project.affectedTestSystems: Provider<Set<TestSystem>>
    get() {
        return providers.environmentVariable(SYSTEM_TEST_AFFECTED_ENV_KEY)
            .map { it.split(";").map { TestSystem.valueOf(it) }.toSet() }
            .orElse(project.affectedTestSystemsService.map { it.affectedTestSystems })
    }

val Project.isSystemTestFederationEnabled: Provider<Boolean>
    get() = provider { currentSystemTestFederationEnabledOrNull }
        .orElse(project.providers.gradleProperty(SYSTEM_TEST_FEDERATION_ENABLED_KEY).map { it.toBoolean() })
