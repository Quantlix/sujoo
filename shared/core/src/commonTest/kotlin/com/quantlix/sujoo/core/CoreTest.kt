package com.quantlix.sujoo.core

import kotlin.test.Test
import kotlin.test.assertEquals

class CoreTest {
    // Proves the test pipeline runs on every target; replaced by the golden fixtures.
    @Test
    fun versionIsExported() = assertEquals("0.0.0", coreVersion())
}
