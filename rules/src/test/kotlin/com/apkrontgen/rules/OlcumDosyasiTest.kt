package com.apkrontgen.rules

import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** V32: telefondan gelecek ölçüm dosyasının uçtan uca yolu (yaz → oku → güncel kurallarla ölç). */
class OlcumDosyasiTest {
    private val cleanFiles = listOf("ayrik/temiz-google", "ayrik/temiz-aosp", "ayrik/temiz-k3").flatMap { d ->
        Fixtures.file(d).listFiles { f -> f.name.endsWith(".facts.json") }!!.sortedBy { it.name }.map { "$d/${it.name}" }
    }

    private fun record(path: String, i: Int, withFacts: Boolean = true): Pair<Measurement.DeviceRecord, Report> {
        val facts = Fixtures.load(path)
        val rep = ReportBuilder.build(facts, Fixtures.ruleSet)
        val summary = ScanSummary.of(rep, 1_700_000_000_000L + i, fromInstalled = true)
            .let { it.copy(packageName = "${it.packageName}.k$i") } // 200+ farklı uygulama gibi
        return Measurement.DeviceRecord(summary, "com.android.vending", false, if (withFacts) facts else null, "2.11.0") to rep
    }

    @Test
    fun largeListRoundTrip() {
        val n = 250
        val pairs = (0 until n).map { i -> record(cleanFiles[i % cleanFiles.size], i) }
        val buf = ByteArrayOutputStream()
        val t0 = System.nanoTime()
        assertEquals(n, Measurement.writeExport(pairs.asSequence().map { it.first }, buf))
        val tmp = File.createTempFile("olcum", ".jsonl.gz").apply { deleteOnExit(); writeBytes(buf.toByteArray()) }
        val back = Measurement.readExport(tmp)
        val load = Measurement.loadDevice(back, Fixtures.ruleSet)
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("Ölçüm dosyası: $n kayıt, ${buf.size() / 1024} KB (gzip), yaz+oku+ölç $ms ms")
        assertEquals(n, load.samples.size)
        assertTrue(load.warnings.isEmpty(), "${load.warnings}")
        // Olgulardan yeniden üretilen bulgular, cihazdaki raporla birebir aynı.
        load.samples.zip(pairs).forEach { (s, p) -> assertEquals(p.second.findings.map { it.ruleId }.toSet(), s.findingIds, s.name) }
        // Yeni çıkarıcı olguları dosyada eksiksiz: davranış sınıfları dahil.
        val withBehaviour = back.count { it.facts?.code?.behaviourClasses != null }
        assertEquals(back.count { it.facts?.code != null }, withBehaviour)
        // Play Store'dan gelenler "temiz" varsayılır (doğrulanmış etiket değil).
        assertTrue(load.samples.all { it.expected == Measurement.Expected.CLEAN })
        assertTrue(buf.size() < 50 * 1024 * 1024, "dosya çok büyük: ${buf.size()}")
    }

    @Test
    fun oldFileWithoutFactsNamesMissingRules() {
        val (rec, _) = record("kalip/abonelik.facts.json", 0, withFacts = false)
        val old = rec.copy(summary = rec.summary.copy(rulesVersion = "0.13.0"), appVersion = null)
        val load = Measurement.loadDevice(listOf(old, old), Fixtures.ruleSet)
        assertEquals(1, load.warnings.size, "${load.warnings}")
        val w = load.warnings.single()
        assertTrue(w.startsWith("2 kayıt kurallar 0.13.0"), w)
        listOf("CODE_SMS_BY_OPERATOR", "CODE_ADMIN_LOCK_RESET", "CODE_WEBVIEW_TOUCH", "CODE_ROOT_DEX_LOADER", "COMP_INCALL_NOT_DIALER", "CODE_CONTACTS_TO_SMS")
            .forEach { assertTrue(it in w, "$it yok: $w") }
        // Güncel sürümle çıkarılmış, olgusuz kayıtta eksik yok.
        val cur = rec.copy(summary = rec.summary.copy(rulesVersion = Fixtures.ruleSet.version))
        assertTrue(Measurement.loadDevice(listOf(cur), Fixtures.ruleSet).warnings.isEmpty())
    }

    @Test
    fun plainJsonlFromOlderAppStillReadable() {
        val (rec, _) = record("ayrik/temiz-k3/atx-uiautomator2.facts.json", 0, withFacts = false)
        val line = RuleJson.json.encodeToString(Measurement.DeviceRecord.serializer(), rec.copy(appVersion = null))
        val tmp = File.createTempFile("eski", ".jsonl").apply { deleteOnExit(); writeText(line + "\n\n") }
        val back = Measurement.readExport(tmp)
        assertEquals(1, back.size)
        assertEquals("cihaz (yalnızca bulgu)", Measurement.loadDevice(back, Fixtures.ruleSet).samples.single().source)
    }

    @Test
    fun oldExtractorFactsAreFlagged() {
        val (rec, _) = record("kalip/abonelik.facts.json", 0) // eski fikstür: behaviourClasses yok
        val load = Measurement.loadDevice(listOf(rec), Fixtures.ruleSet)
        assertTrue(load.warnings.single().contains("eski çıkarıcı"), "${load.warnings}")
    }

    @Test
    fun versionCompare() {
        assertTrue(Measurement.versionLess("0.13.0", "0.14.0"))
        assertTrue(Measurement.versionLess("0.13.0 · paket 12", "0.14.0"))
        assertFalse(Measurement.versionLess("0.14.0", "0.14.0"))
        assertFalse(Measurement.versionLess("0.14.1", "0.14.0"))
        assertTrue(Measurement.versionLess("0.9.0", "0.14.0"))
    }
}
