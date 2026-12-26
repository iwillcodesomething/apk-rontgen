package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** V27: reklam dolandırıcılığı kalıbı ve meşru karşılığı (reklamlı e-kitap okuyucu, sayfa çevirmek için dokunma üretir). */
class KalipV27Test {
    private fun report(path: String) = ReportBuilder.build(Fixtures.load(path), Fixtures.ruleSet)

    @Test
    fun adFraudCaught() {
        // V31: aynı sınıfta web sayfası açıp sahte dokunma gönderiyor (CODE_WEBVIEW_TOUCH) → kalıp.
        val r = report("kalip2/reklam-tiklayici.facts.json")
        assertTrue(r.patterns.any { it.id == "PAT_AD_FRAUD" }, r.patterns.toString())
        assertTrue(r.findings.any { it.ruleId == "CODE_WEBVIEW_TOUCH" })
        assertTrue(r.findings.any { it.ruleId == "CODE_TOUCH_INJECTION" })
    }

    @Test
    fun readerWithAdsNotFlagged() {
        val r = report("olcum-sdk/e-okuyucu.facts.json")
        assertTrue(r.findings.any { it.ruleId == "CODE_TOUCH_INJECTION" && !it.uncertainOrigin })
        // Reklam kütüphanesinin kendi simge/bileşen değiştirme kodu kalıba sayılmaz.
        assertTrue(r.findings.filter { it.ruleId == "CODE_HIDE_ICON" }.all { it.uncertainOrigin })
        assertFalse(r.patterns.any { it.id == "PAT_AD_FRAUD" })
        assertTrue(r.level <= RiskLevel.MEDIUM, "${r.score} ${r.level}")
    }
}
