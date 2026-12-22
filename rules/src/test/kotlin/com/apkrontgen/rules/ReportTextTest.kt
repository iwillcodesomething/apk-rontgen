package com.apkrontgen.rules

import com.apkrontgen.core.i18n.Tr
import kotlin.test.Test
import kotlin.test.assertTrue

class ReportTextTest {
    @Test
    fun plainReportHasEvidenceAndLimits() {
        val r = ReportBuilder.build(Fixtures.load("sentetik/riskli.facts.json"), Fixtures.ruleSet)
        val txt = ReportText.plain(r, "2026-12-20 23:00", "0.9.0")
        r.findings.forEach { f -> assertTrue(f.title in txt, "Eksik bulgu: ${f.ruleId}") }
        assertTrue("com.example.riskli.update.AppUpdateManager.installApk" in txt)
        ReportBuilder.LIMITATIONS.forEach { assertTrue(it in txt) }
        assertTrue("kesin güvenli" !in txt && "Güvenlik garantisi vermez" in txt)
        assertTrue("Karar ve gerekçesi" in txt)
    }

    @Test
    fun englishRulesAndReport() {
        // Her kuralın İngilizce metni olmalı.
        Fixtures.ruleSet.rules.forEach { assertTrue(it.en != null && it.en!!.title.isNotBlank(), "İngilizce eksik: ${it.id}") }
        Tr.lang = "en"
        try {
            val r = ReportBuilder.build(Fixtures.load("sentetik/riskli.facts.json"), Fixtures.ruleSet)
            val txt = ReportText.plain(r, "2026-12-20 23:00", "0.9.0")
            assertTrue("Signs of malware (" in txt && "Privacy notes (" in txt && "Limits of this report" in txt, txt.take(400))
            r.findings.forEach { f -> assertTrue(f.title == Fixtures.ruleSet.rules.first { it.id == f.ruleId }.en!!.title) }
            assertTrue(r.level.label in listOf("Low", "Medium", "High", "Very high"), r.level.label)
        } finally {
            Tr.lang = "tr"
        }
    }
}
