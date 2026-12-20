package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertEquals

class RuleIndexTest {
    @Test
    fun indexLoadsFromClasspath() {
        val index = RuleJson.parseIndex(ClasspathRuleSource.open("index.json"))
        assertEquals(1, index.schemaVersion)
    }
}
