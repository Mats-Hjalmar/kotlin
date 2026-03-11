import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import java.nio.file.Path
import kotlin.collections.component1
import kotlin.collections.component2
import kotlin.collections.map
import kotlin.collections.mapNotNull
import kotlin.collections.orEmpty

/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

internal data class DeclaredTestSystem(
    val name: String,
    val home: String,
    val includes: List<String>,
    val excludes: List<String>,
    val subsystems: List<DeclaredTestSystem>,
)

internal fun JsonNode.toDeclaredTestSystem(key: String): DeclaredTestSystem {
    return DeclaredTestSystem(
        name = key,
        home = get("home")?.asText() ?: error("No home for $key"),
        includes = get("include")?.valueStream()?.toList().orEmpty().map { it.asText() },
        excludes = get("excludes")?.valueStream()?.toList().orEmpty().map { it.asText() },
        subsystems = get("subsystems")?.properties().orEmpty().mapNotNull { (key, value) -> value.toDeclaredTestSystem(key) },
    )
}

internal fun Path.readDeclaredTestSystems(): List<DeclaredTestSystem> {
    val mapper = ObjectMapper(YAMLFactory()).registerKotlinModule()
    val node = mapper.readTree(this.toFile())
    return node.properties().mapNotNull { (key, value) ->
        if (key.startsWith("$")) return@mapNotNull null
        value.toDeclaredTestSystem(key)
    }
}
