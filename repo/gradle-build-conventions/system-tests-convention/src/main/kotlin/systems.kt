package org.jetbrains.kotlin.systemTest.gradle

import org.gradle.api.Project
import org.jetbrains.kotlin.testFederation.TestSystem
import org.jetbrains.kotlin.testFederation.TestSystemInfo
import org.jetbrains.kotlin.testFederation.all
import java.nio.file.Path
import kotlin.io.path.Path

/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */


internal val Project.testSystem: TestSystem
    get() {
        val projectDir = this.projectDir.toPath()
        return TestSystemInfo.all.lastOrNull { info -> projectDir in info }?.system ?: return TestSystem.Unknown
    }


internal fun affectedTestSystems(changedFilePaths: List<String>): Set<TestSystem> {
    val affected = mutableSetOf<TestSystem>()
    changedFilePaths.forEach { path ->
        TestSystemInfo.all.forEach { info ->
            if (Path(path) in info) affected.add(info.system)
        }
    }

    if (TestSystem.Compiler in affected) {
        affected.add(TestSystem.Unknown)
    }

    return affected
}

private operator fun TestSystemInfo.contains(path: Path): Boolean {
    return include.any { include -> path.fileSystem.getPathMatcher("glob:$include").matches(path) } &&
            exclude.none { exclude -> path.fileSystem.getPathMatcher("glob:${exclude}").matches(path) }
}
