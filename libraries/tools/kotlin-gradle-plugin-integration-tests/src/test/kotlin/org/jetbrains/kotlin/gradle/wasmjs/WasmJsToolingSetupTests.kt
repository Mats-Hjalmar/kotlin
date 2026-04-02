/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.gradle.wasmjs

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.gradle.util.GradleVersion
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.testbase.*
import org.jetbrains.kotlin.gradle.testing.prettyPrinted
import org.jetbrains.kotlin.gradle.uklibs.applyMultiplatform
import java.nio.file.Path
import kotlin.io.path.*
import kotlin.test.assertEquals

@MppGradlePluginTests
@OptIn(ExperimentalWasmDsl::class)
class WasmJsToolingSetupTests : KGPBaseTest() {

    @GradleTest
    // we're testing KGP behaviour - the Gradle version isn't important, so just test the latest
    @GradleTestVersions(minVersion = TestVersions.Gradle.MAX_SUPPORTED)
    fun `verify kotlinWasmToolingSetup project installs successfully, using Yarn`(gradleVersion: GradleVersion) {
        testKotlinWasmToolingSetup(gradleVersion, yarn = true)
    }

    @GradleTest
    // we're testing KGP behaviour - the Gradle version isn't important, so just test the latest
    @GradleTestVersions(minVersion = TestVersions.Gradle.MAX_SUPPORTED)
    fun `verify kotlinWasmToolingSetup project installs successfully, using NPM`(gradleVersion: GradleVersion) {
        testKotlinWasmToolingSetup(gradleVersion, yarn = false)
    }

    /**
     * If this test fails, it could be because KGP's embedded lockfile is not up to date.
     * Use the `:kotlin-gradle-plugin-npm-versions-codegen` project to update KGP's lockfiles.
     */
    private fun testKotlinWasmToolingSetup(
        gradleVersion: GradleVersion,
        yarn: Boolean,
    ) {
        project(
            "empty",
            gradleVersion = gradleVersion,
        ) {
            addKgpToBuildScriptCompilationClasspath()

            buildScriptInjection {
                project.applyMultiplatform {
                    wasmJs().browser()
                }
            }

            val kotlinHome = projectPath.resolve("tmp-kotlin-home")

            build(
                ":kotlinWasmToolingSetup",
                "-Pkotlin.user.home=${kotlinHome.invariantSeparatorsPathString}",
                "-Pkotlin.js.yarn=$yarn",
            ) {
                assertTasksExecuted(":kotlinWasmToolingSetup")

                val kgpToolingNpmProjectDir = findKgpToolingNpmProjectDir(kotlinHome)

                verifyPackageJsonDependencies(kgpToolingNpmProjectDir)

                verifyInstalledLockfile(
                    expectedLockfile = if (yarn) loadKgpYarnLockFile else loadKgpPackageLockFile,
                    actualLockfile = kgpToolingNpmProjectDir
                        .resolve(if (yarn) "yarn.lock" else "package-lock.json"),
                )
            }
        }
    }

    companion object
}

private fun verifyPackageJsonDependencies(kgpToolingNpmProjectDir: Path) {
    val kotlinNpmToolingPackageJson = kgpToolingNpmProjectDir.resolve("package.json")

    val packageJson = PartialPackageJson.fromJson(kotlinNpmToolingPackageJson.readText())

    assertEquals(
        PartialPackageJson(
            name = "kotlin-npm-tooling",
            dependencies = mapOf(
                "@swc/helpers" to "0.5.19",
                "css-loader" to "7.1.4",
                "karma" to "github:Kotlin/karma#6.4.5",
                "karma-chrome-launcher" to "3.2.0",
                "karma-firefox-launcher" to "2.1.3",
                "karma-ie-launcher" to "1.0.0",
                "karma-mocha" to "2.0.1",
                "karma-opera-launcher" to "1.0.0",
                "karma-safari-launcher" to "1.0.0",
                "karma-sourcemap-loader" to "0.4.0",
                "karma-webpack" to "5.0.1",
                "kotlin-web-helpers" to "3.0.0",
                "mini-css-extract-plugin" to "2.10.0",
                "mocha" to "11.7.5",
                "sass" to "1.97.3",
                "sass-loader" to "16.0.7",
                "source-map-loader" to "5.0.0",
                "source-map-support" to "0.5.21",
                "style-loader" to "4.0.0",
                "to-string-loader" to "1.2.0",
                "typescript" to "5.9.3",
                "webpack" to "5.101.3",
                "webpack-cli" to "6.0.1",
                "webpack-dev-server" to "5.2.3",
            ),
            devDependencies = emptyMap(),
            peerDependencies = emptyMap(),
            optionalDependencies = emptyMap(),
            bundledDependencies = emptyList(),
        ).prettyPrinted,
        packageJson.prettyPrinted,
    )
}

@Serializable
private data class PartialPackageJson(
    val name: String,
    val dependencies: Map<String, String>,
    val devDependencies: Map<String, String>,
    val peerDependencies: Map<String, String>,
    val optionalDependencies: Map<String, String>,
    val bundledDependencies: List<JsonElement>,
) {
    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
        }

        fun fromJson(jsonString: String): PartialPackageJson {
            return json.decodeFromString(jsonString)
        }
    }
}

/**
 * Check the actual installed lockfile matches the one embedded into KGP.
 *
 * This implicitly verifies the lockfile is valid when run `--offline`.
 * We need to make sure that Yarn/npm doesn't automatically update the lockfile.
 */
private fun verifyInstalledLockfile(
    expectedLockfile: String,
    actualLockfile: Path,
) {
    val expectedLockfileNormalized: String
    val actualLockfileNormalized: String

    if (actualLockfile.name == "package-lock.json") {
        expectedLockfileNormalized = normalizePackageLockJsonFile(expectedLockfile)
        actualLockfileNormalized = normalizePackageLockJsonFile(actualLockfile.readText())
    } else {
        expectedLockfileNormalized = expectedLockfile
        actualLockfileNormalized = actualLockfile.readText()
    }

    assertEquals(expectedLockfileNormalized, actualLockfileNormalized)
}

/**
 * `npm install` adds random `peer: true` entries to the lockfile.
 * https://github.com/npm/cli/issues/8690
 * We don't care about these entries, so we remove them.
 */
private fun normalizePackageLockJsonFile(packageLockJson: String): String {
    return packageLockJson.lines()
        .filter { line -> line.trim() != """"peer": true""" }
        .joinToString("\n")
}

/**
 * Locate the kotlin-npm-tooling project directory within the Kotlin home directory.
 * Fails if a single npm project cannot be found.
 *
 * The location changes, based on KGP's npm tooling dependencies and whether Yarn or NPM is used.
 *
 * The test uses a fresh `.kotlin` directory, so only one project should be present.
 */
private fun findKgpToolingNpmProjectDir(kotlinHome: Path): Path {
    val candidates =
        kotlinHome.walk(PathWalkOption.INCLUDE_DIRECTORIES)
            .filter { f -> f.isDirectory() }
            .filter { f -> f.parent.parent.name == "kotlin-npm-tooling" }
            .filter { f ->
                val packageJson = f.resolve("package.json")
                    .takeIf(Path::exists)
                    ?.readText().orEmpty()
                packageJson.contains("\"name\": \"kotlin-npm-tooling\"")
            }
            .toList()

    if (candidates.size == 1) {
        return candidates.single()
    } else {
        error(
            buildString {
                appendLine("Expected one kotlin-npm-tooling project in .kotlin home, but found ${candidates.size}")
                append(candidates.joinToString("\n") { it.relativeToOrSelf(kotlinHome).toString() })
            }.trim()
        )
    }
}

private val loadKgpPackageLockFile: String by lazy {
    readResource("org/jetbrains/kotlin/gradle/targets/js/npm/package-lock.json")
}

private val loadKgpYarnLockFile: String by lazy {
    readResource("org/jetbrains/kotlin/gradle/targets/js/yarn/yarn.lock")
}

private fun readResource(location: String): String {
    val inputStream = {}::class.java.classLoader?.getResourceAsStream(location)
    requireNotNull(inputStream) { "Could not find resource at $location" }
    return inputStream.bufferedReader().use { it.readText() }
}
