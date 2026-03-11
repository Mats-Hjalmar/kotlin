import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.jetbrains.kotlin.tooling.core.withClosure
import kotlin.io.path.createParentDirectories
import kotlin.io.path.writeText

/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

@Suppress("unused")
abstract class GenerateTestFederationRuntimeCodeTask : DefaultTask() {
    @get:InputFile
    val declaredSystems: RegularFileProperty = project.objects.fileProperty()
        .convention(project.isolated.rootProject.projectDirectory.file("repo/testSystems.yaml"))

    @get:OutputDirectory
    val outputDir: DirectoryProperty = project.objects.directoryProperty()
        .convention(project.layout.buildDirectory.dir("genSrc"))

    @TaskAction
    fun generateCode() {
        val systems = declaredSystems.get().asFile.toPath().readDeclaredTestSystems()

        outputDir.asFile.get().toPath().resolve("contractAnnotations.kt").createParentDirectories().writeText(
            buildString {
                this += "// This file is generated automatically. DO NOT MODIFY IT MANUALLY"
                this += "// See ${this.javaClass.simpleName}"
                this += "|package org.jetbrains.kotlin.testFederation"
                this += "|import org.junit.jupiter.api.Tag"
                this += "|"

                for (system in systems.withClosure<DeclaredTestSystem> { system -> system.subsystems }) {
                    this += "|@Tag(\"contract:${system.name}\")"
                    this += "|annotation class ${system.name}Contract"
                    this += "|"
                }
            }.trimMargin()
        )

        val allSystems = systems.withClosure<DeclaredTestSystem> { system -> system.subsystems }

        outputDir.asFile.get().toPath().resolve("systems.kt").createParentDirectories().writeText(
            buildString {
                this += "package org.jetbrains.kotlin.systemTest"
                this += "|"
                this += "|enum class TestSystem {"
                for (system in allSystems) {
                    this += "|    ${system.name},"
                }
                this += "|    Unknown,"
                this += "|}"
                this += "|"
            }.trimMargin()
        )
    }
}


private operator fun StringBuilder.plusAssign(s: String) {
    this.appendLine(s)
}
