package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MeasurementTest {
    /** Bulgu kimliklerinden yeniden hesaplanan puan, tam raporun puanıyla aynı olmalı. */
    @Test
    fun replayMatchesReport() {
        for (name in listOf("sentetik/riskli", "sentetik/tehlikeli", "sentetik/temiz", "olcum/apk-rontgen-0.9.0-github", "olcum/apk-rontgen-0.9.0-play")) {
            val r = ReportBuilder.build(Fixtures.load("$name.facts.json"), Fixtures.ruleSet)
            val replay = Measurement.replay(r.findings.map { it.ruleId }.toSet(), Fixtures.ruleSet)
            assertEquals(r.score, replay.score, name)
        }
    }

    /** Kabul ölçütleri mevcut kümede sağlanmalı (temiz yüksek+ < %5, zararlı orta altı < %10). */
    @Test
    fun targetsOnCurrentSet() {
        val samples = listOf(
            "temiz" to Measurement.Expected.CLEAN, "riskli" to Measurement.Expected.RISKY, "tehlikeli" to Measurement.Expected.MALICIOUS,
        ).map { (n, e) -> Measurement.Sample(n, e, Fixtures.findingIds(Fixtures.load("sentetik/$n.facts.json")), "fikstür") } +
            listOf("apk-rontgen-0.9.0-github", "apk-rontgen-0.9.0-play").map { n ->
                Measurement.Sample(n, Measurement.Expected.CLEAN, Fixtures.findingIds(Fixtures.load("olcum/$n.facts.json")), "fikstür")
            }
        val s = Measurement.measure(samples, Fixtures.ruleSet)
        assertTrue(s.cleanHighRate < 0.05, "Temiz kümede yüksek+: ${s.cleanHighRate}")
        assertTrue(s.maliciousBelowMediumRate < 0.10, "Zararlıda orta altı: ${s.maliciousBelowMediumRate}")
    }

    @Test
    fun deviceRecordLabels() {
        val s = ScanSummary("a.b", sha256 = "x", scannedAt = 1, score = 0, level = RiskLevel.LOW, rulesVersion = "0")
        assertEquals(Measurement.Expected.CLEAN, Measurement.expectedOf(Measurement.DeviceRecord(s, "com.android.vending")))
        assertEquals(Measurement.Expected.UNKNOWN, Measurement.expectedOf(Measurement.DeviceRecord(s, "com.android.chrome")))
    }
}
