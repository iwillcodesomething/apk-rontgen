package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertTrue

/** V15: her zararlı davranış kalıbı kendi sentetik örneğinde yakalanır; temiz örneklerde hiçbiri tetiklenmez. */
class PatternTest {
    private fun report(path: String) = ReportBuilder.build(Fixtures.load(path), Fixtures.ruleSet)

    // V30: kalıp yalnızca kötü niyet işareti olan fikstürlerde; düşenler V30Beklenti.dusen'de nedeniyle.
    private val expected = V30Beklenti.yuksek

    @Test
    fun droppedSamplesStayMediumWithoutPattern() {
        for ((path, why) in V30Beklenti.dusen) {
            val r = report("$path.facts.json")
            assertTrue(r.patterns.isEmpty(), "$path: $why")
            assertTrue(r.level <= RiskLevel.MEDIUM, "$path: ${r.score}")
            assertTrue(r.findings.isNotEmpty(), "$path: bulgular raporda görünmeli")
        }
    }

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
