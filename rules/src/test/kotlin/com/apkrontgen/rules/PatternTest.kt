package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertTrue

/** V15: her zararlı davranış kalıbı kendi sentetik örneğinde yakalanır; temiz örneklerde hiçbiri tetiklenmez. */
class PatternTest {
    private fun report(path: String) = ReportBuilder.build(Fixtures.load(path), Fixtures.ruleSet)

    private val expected = mapOf(
        "kalip/banka-truva" to "PAT_BANKER",
        "kalip/dropper" to "PAT_DROPPER",
        "kalip/casus" to "PAT_SPYWARE",
        "kalip/abonelik" to "PAT_SUBSCRIPTION",
        "kalip/yonetici-fidye" to "PAT_ADMIN_ABUSE",
    )

    @Test
    fun eachPatternCaught() {
        for ((path, id) in expected) {
            val r = report("$path.facts.json")
            assertTrue(r.patterns.any { it.id == id }, "$path: ${r.patterns.map { it.id }} bulgular=${r.findings.map { it.ruleId }}")
            assertTrue(r.level >= RiskLevel.HIGH, "$path: ${r.score} ${r.level}")
        }
    }

    @Test
    fun cleanAppsMatchNoPattern() {
        val clean = listOf("sentetik/temiz", "gercek/amazon-shopping-32.21", "gercek/1000kitap-2.47.3", "gercek/112-acil-1.2.0",
            "olcum/apk-rontgen-0.9.0-github", "olcum/apk-rontgen-0.9.0-play")
        for (c in clean) {
            val r = report("$c.facts.json")
            assertTrue(r.patterns.isEmpty(), "$c: ${r.patterns.map { it.id }}")
            assertTrue(r.level <= RiskLevel.MEDIUM, "$c: ${r.score}")
        }
    }

    @Test
    fun patternEvidenceChainIsComplete() {
        for ((path, id) in expected) {
            val r = report("$path.facts.json")
            val p = r.patterns.first { it.id == id }
            val ids = r.findings.map { it.ruleId }.toSet()
            assertTrue(p.ruleIds.all { it in ids }, "$path: kalıbın her parçası raporda kanıtlı bulgu olmalı")
        }
    }
}
