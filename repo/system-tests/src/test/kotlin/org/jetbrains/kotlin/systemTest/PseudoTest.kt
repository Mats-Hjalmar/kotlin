/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.testFederation

import org.jetbrains.kotlin.systemTest.SmokeTest
import org.junit.jupiter.api.Test

class PseudoTest {
    @Test
    fun `system test`() {

    }

    @SmokeTest
    @Test
    fun `smoke test`() {

    }

    @CompilerContract
    @Test
    fun `compiler contract test`() {

    }

    @WasmContract
    @Test
    fun `wasm contract test`() {

    }
}
