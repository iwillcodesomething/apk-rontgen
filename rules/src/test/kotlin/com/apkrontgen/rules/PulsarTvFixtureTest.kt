package com.apkrontgen.rules

import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Referans örnek: "Pulsar TV" (com.pulsartv.app.debug, 2.1.0).
 * İkili APK repoya GİRMEZ (değişmez kural 8); test, ondan çıkarılmış fixtures/pulsartv/pulsartv.facts.json ile çalışır.
 * Fikstür henüz yoksa test ATLANIR (raporda "skipped" görünür).
 *
 * Kapsam sürüme göre genişler: V1 manifest/imza/izin, V2 kod ve adresler, V3 takipçiler.
 */
class PulsarTvFixtureTest {
    private val path = "pulsartv/pulsartv.facts.json"

    private fun ids(): Set<String> {
        assumeTrue("Pulsar TV fikstürü henüz yok", Fixtures.file(path).exists())
        return Fixtures.findingIds(Fixtures.load(path))
    }

    @Test
    fun v1MustFind() {
        val ids = ids()
        for (id in listOf("SIG_DEBUG_CERT", "MAN_DEBUGGABLE", "PERM_INSTALL_PACKAGES", "PERM_AD_ID", "NET_CLEARTEXT"))
            assertTrue(id in ids, "Pulsar TV: bulunmalıydı $id (bulunanlar: $ids)")
    }

    @Test
    fun v2MustFind() {
        val ids = ids()
        for (id in listOf("CODE_REMOTE_INSTALL", "NET_HTTP_URLS", "WEB_JS_BRIDGE", "NET_IPTV_PANEL"))
            assertTrue(id in ids, "Pulsar TV: bulunmalıydı $id (bulunanlar: $ids)")
        val urls = Fixtures.ruleSet.engine.evaluate(Fixtures.load(path)).first { it.ruleId == "NET_HTTP_URLS" }.evidence.map { it.value }
        assertTrue(urls.any { "node19.botkeep.cloud:61151" in it }, "Pulsar TV: http://node19.botkeep.cloud:61151 bulunmalıydı: $urls")
    }

    @Test
    fun v3Trackers() {
        assumeTrue("Pulsar TV fikstürü henüz yok", Fixtures.file(path).exists())
        val trackers = Fixtures.ruleSet.engine.detectTrackers(Fixtures.load(path)).map { it.id }.toSet()
        assertTrue("firebase_analytics" in trackers && "mixpanel" in trackers, "Pulsar TV takipçileri: $trackers")
        assertTrue("PERM_AD_ID" in ids())
    }

    @Test
    fun v4ScoreBand() {
        assumeTrue("Pulsar TV fikstürü henüz yok", Fixtures.file(path).exists())
        val report = ReportBuilder.build(Fixtures.load(path), Fixtures.ruleSet)
        assertTrue(report.level >= RiskLevel.HIGH, "Pulsar TV puanı ${report.score} (${report.level})")
    }

    @Test
    fun v1MustNotFind() {
        val ids = ids()
        for (id in listOf("PERM_SMS", "PERM_CONTACTS", "PERM_LOCATION", "PERM_BACKGROUND_LOCATION", "COMP_ACCESSIBILITY", "CODE_DYNAMIC_LOADING", "CODE_SMS_SEND"))
            assertTrue(id !in ids, "Pulsar TV: yanlış pozitif $id")
    }
}
