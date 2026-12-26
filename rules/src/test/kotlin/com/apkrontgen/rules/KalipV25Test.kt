package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** V25: kamuya açık raporlardaki dört yeni aile ve her birinin meşru karşılığı (yanlış alarm kontrolü). */
class KalipV25Test {
    private fun report(path: String) = ReportBuilder.build(Fixtures.load(path), Fixtures.ruleSet)
    private fun pats(path: String) = report(path).patterns.map { it.id }
    private fun ids(path: String) = report(path).findings.map { it.ruleId }

    @Test
    fun clipperCaughtWalletNot() {
        assertTrue("PAT_CLIPPER" in pats("kalip2/pano-korsani.facts.json"))
        // Gerçek cüzdan panoya yazar ve panoyu dinler ama sabit adres taşımaz.
        assertFalse("CODE_CLIPBOARD_HIJACK" in ids("olcum-sdk/kripto-cuzdan.facts.json"))
    }

    @Test
    fun seedStealerCaughtWalletNot() {
        assertTrue("PAT_SEED_STEALER" in pats("kalip2/kurtarma-ifadesi-hirsizi.facts.json"))
        // Cüzdan "recovery phrase" yazar, kimlik okuyucu OCR kullanır; ikisi de fotoğraf izni istemez.
        assertFalse("CODE_SEED_OCR" in ids("olcum-sdk/kripto-cuzdan.facts.json"))
        assertFalse("CODE_SEED_OCR" in ids("olcum-sdk/kimlik-okuyucu.facts.json"))
    }

    @Test
    fun nfcRelayCaughtIdReaderNot() {
        assertTrue("PAT_NFC_RELAY" in pats("kalip2/nfc-aktarma.facts.json"))
        val r = report("olcum-sdk/kimlik-okuyucu.facts.json")
        assertTrue(r.findings.any { it.ruleId == "CODE_NFC_CARD_READ" })
        assertTrue(r.patterns.isEmpty())
        assertTrue(r.level <= RiskLevel.MEDIUM)
    }

    @Test
    fun callHijackCaughtDialerNot() {
        // V30: arama korsanı fikstüründe kötü niyet işareti (banka hedef listesi) yok → kalıp yok, Orta (V30Beklenti.dusen).
        assertTrue("PAT_CALL_HIJACK" !in pats("kalip2/arama-korsani.facts.json"))
        val r = report("olcum-sdk/arama-uygulamasi.facts.json")
        assertTrue(r.findings.any { it.ruleId == "COMP_INCALL_SERVICE" })
        assertFalse(r.findings.any { it.ruleId == "PERM_CALL_LOG" })
        assertTrue(r.patterns.isEmpty())
        assertTrue(r.level <= RiskLevel.MEDIUM)
    }
}
