package com.apkrontgen.rules

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * V29: ayrık değerlendirme (docs/degerlendirme.md). Kalıp ve kural yazarken kullanılmamış gerçek, açık kaynak
 * Android uygulamaları (AOSP, android-35 öykünücü kalıbı). Öykünücü kalıbı genel AOSP test anahtarıyla imzalı olduğu için
 * davranış ölçümünde imza, gerçek bir yayın imzasıyla değiştirilir; ham sonuç ayrıca raporlanır.
 */
class AyrikDegerlendirmeTest {
    private val dir = File(Fixtures.dir, "ayrik/temiz-aosp")
    private val neutralSigning by lazy { Fixtures.load("olcum-sdk/banka.facts.json").signing }
    private fun all() = dir.listFiles { f -> f.name.endsWith(".facts.json") }!!.sortedBy { it.name }

    @Test
    fun cleanAospBehaviourFalseAlarmAtMostFivePercent() {
        val files = all()
        assertTrue(files.size >= 20, "küme eksik: ${files.size}")
        val high = files.mapNotNull { f ->
            val facts = Fixtures.load("ayrik/temiz-aosp/${f.name}").copy(signing = neutralSigning)
            val r = ReportBuilder.build(facts, Fixtures.ruleSet)
            if (r.level >= RiskLevel.HIGH) "${f.name}: ${r.score} ${r.findings.map { it.ruleId }}" else null
        }
        val rate = high.size.toDouble() / files.size
        println("Ayrık temiz (imza nötr): ${high.size}/${files.size} Yüksek+ → %.1f%%".format(rate * 100))
        assertTrue(rate <= 0.05, "Yanlış alarm eşiği aşıldı (%5):\n" + high.joinToString("\n"))
    }

    @Test
    fun publicTestKeyIsStillReported() {
        // İmza nötrlenmeden: genel test anahtarı her örnekte görünür olmalı (kural sessizce kaybolmasın).
        all().forEach { f ->
            val r = ReportBuilder.build(Fixtures.load("ayrik/temiz-aosp/${f.name}"), Fixtures.ruleSet)
            assertTrue(r.findings.any { it.ruleId == "SIG_PUBLIC_TEST_KEY" }, f.name)
        }
    }

    /** V30: ikinci küme (Google imzalı 20 uygulama) artık geliştirme kümesi; ham haliyle (imza nötrlemesi yok) Yüksek+ ≤ %5. */
    @Test
    fun googleDevSetNoFalseAlarm() {
        val files = File(Fixtures.dir, "ayrik/temiz-google").listFiles { f -> f.name.endsWith(".facts.json") }!!
        val high = files.map { f -> f.name to ReportBuilder.build(Fixtures.load("ayrik/temiz-google/${f.name}"), Fixtures.ruleSet) }
            .filter { it.second.level >= RiskLevel.HIGH }.map { "${it.first}: ${it.second.score} ${it.second.patterns.map { p -> p.id }}" }
        assertTrue(high.size.toDouble() / files.size <= 0.05, high.joinToString("\n"))
    }
}
