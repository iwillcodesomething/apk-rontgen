package com.apkrontgen.rules

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * V22: gerçek SDK'larla derlenen meşru örnek uygulamalar (olcum-uygulamalari/) ve kamuya açık raporlardaki
 * davranışlara göre üretilen zararlı fikstürler (tools/fixtures/kalip-uret.py) üzerinde kabul ölçütleri.
 */
class OlcumKumesiTest {
    private fun report(path: String) = ReportBuilder.build(Fixtures.load(path), Fixtures.ruleSet)
    private fun names(dir: String) = File(Fixtures.dir, dir).listFiles { f -> f.name.endsWith(".facts.json") }!!.map { it.name.removeSuffix(".facts.json") }.sorted()
    private val beklenen = mapOf("ebeveyn-denetimi" to "RISKY", "uygulama-magazasi" to "RISKY")

    @Test
    fun cleanSdkAppsStayBelowHigh() {
        val list = names("olcum-sdk")
        assertTrue(list.size >= 10)
        list.filter { it !in beklenen }.forEach { n ->
            val r = report("olcum-sdk/$n.facts.json")
            assertTrue(r.level <= RiskLevel.MEDIUM, "$n: ${r.score} ${r.level} ${r.findings.map { it.ruleId }}")
            assertTrue(r.patterns.isEmpty(), "$n: ${r.patterns.map { it.id }}")
        }
    }

    @Test
    fun newMaliciousSamplesAtLeastHigh() {
        val list = names("kalip2")
        assertTrue(list.size >= 7)
        list.forEach { n ->
            val r = report("kalip2/$n.facts.json")
            if ("kalip2/$n" in V30Beklenti.yuksek) {
                assertTrue(r.level >= RiskLevel.HIGH, "$n: ${r.score} ${r.level}")
                assertTrue(r.patterns.isNotEmpty(), "$n: kalıp beklenir")
            } else assertTrue("kalip2/$n" in V30Beklenti.dusen, "$n: V30Beklenti'de yok")
        }
    }

    @Test
    fun stagedLoaderCaught() {
        val r = report("kalip2/gizli-yukleyici.facts.json")
        assertTrue(r.patterns.any { it.id == "PAT_STAGED_LOADER" }, r.patterns.toString())
    }

    @Test
    fun obfuscatedLibraryCodeIsHalved() {
        val r = report("olcum-sdk/reklamli-oyun.facts.json")
        val dyn = r.findings.first { it.ruleId == "CODE_DYNAMIC_LOADING" }
        assertTrue(dyn.uncertainOrigin)
        assertEquals(10, dyn.weight)
        assertTrue(dyn.evidence.all { "karartılmış" in (it.detail ?: "") || "obfuscated" in (it.detail ?: "") })
        // Açık adlı (karartılmamış) kaynakta tam ağırlık.
        val m = report("kalip2/gizli-yukleyici.facts.json").findings.first { it.ruleId == "CODE_DYNAMIC_LOADING" }
        assertFalse(m.uncertainOrigin)
        assertEquals(20, m.weight)
    }

    @Test
    fun obfuscatedNames() {
        val e = Fixtures.ruleSet.engine
        assertTrue(e.isObfuscatedName("o51") && e.isObfuscatedName("a.b.c") && e.isObfuscatedName("ab\$c"))
        assertFalse(e.isObfuscatedName("com.ornek.Is") || e.isObfuscatedName("androidx.work.impl.Helper"))
    }

    @Test
    fun defaultSmsAppNotCountedAsSmsAbuse() {
        val r = report("olcum-sdk/sms-uygulamasi.facts.json")
        val ids = r.findings.map { it.ruleId }
        assertTrue("PERM_SMS_DEFAULT_APP" in ids && "PERM_SMS" !in ids, ids.toString())
        // SMS solucanı varsayılan SMS uygulaması değil: tam SMS bulgusu.
        assertTrue(report("kalip2/sms-solucani.facts.json").findings.any { it.ruleId == "PERM_SMS" })
    }
}
