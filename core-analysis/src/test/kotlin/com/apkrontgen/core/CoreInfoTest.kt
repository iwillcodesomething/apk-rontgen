package com.apkrontgen.core

import kotlin.test.Test
import kotlin.test.assertTrue

class CoreInfoTest {
    @Test
    fun schemaVersionIsPositive() {
        assertTrue(CoreInfo.FACTS_SCHEMA_VERSION > 0)
    }
}
