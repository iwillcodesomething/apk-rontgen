package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * V32: kötü niyet kanıtı olmayan ama izleme yetkileri birleşen uygulamalarda rapor "güvenli" gibi okunmamalı:
 * birleşen yetkileri ve kanıt bulunmadığını sade Türkçe söyler. Puan, seviye ve öneriler (yalıtma yok) değişmez.
 */
class RaporDiliTest {
    private fun report(path: String) = ReportBuilder.build(Fixtures.load("$path.facts.json"), Fixtures.ruleSet)

    @Test
    fun monitoringCombinationIsSpelledOut() {
        val expect = mapOf(
            "kalip/casus" to listOf("SMS okuma", "arama geçmişi", "rehber", "arka planda konum", "mikrofon"),
            "kalip2/takip-yazilimi" to listOf("SMS okuma", "tüm bildirimleri okuma", "erişilebilirlik", "mikrofon"),
            "kalip2/sms-solucani" to listOf("SMS okuma", "SMS gönderme", "rehber", "erişilebilirlik"),
        )
        for ((path, names) in expect) {
            val r = report(path)
            // Puan ve seviye V31 ile aynı: kanıt kapısında Orta.
            assertEquals(49, r.score, path); assertEquals(RiskLevel.MEDIUM, r.level, path)
            val v = r.verdict!!
            assertTrue("Kötü niyet kanıtı bulunmadı" in v.headline, "$path: ${v.headline}")
            assertFalse("Belirgin bir zararlı belirtisi yok" in v.headline, path)
            names.forEach { n -> assertTrue(n in v.summary, "$path: '$n' yok: ${v.summary}") }
            assertTrue("kanıtlamaz" in v.summary, path)
            // Zararlı belirti yokken yalıtma, internet kesme veya izin kapatma önerilmez.
            assertFalse(v.suggestIsolation, path)
            assertTrue(v.permissionsToDeny.isEmpty(), path)
            assertTrue((v.steps + v.summary).none { "internet" in it.lowercase() || "koruma seçenek" in it }, "$path: ${v.steps}")
        }
    }

    @Test
    fun ordinaryAppKeepsUsualWording() {
        val r = report("sentetik/temiz")
        assertFalse("izleme yetkileri" in r.verdict!!.headline)
    }

    @Test
    fun patternReportsUnchanged() {
        val r = report("kalip/banka-truva")
        assertTrue(r.level >= RiskLevel.HIGH)
        assertFalse("izleme yetkileri" in r.verdict!!.headline)
    }
}
