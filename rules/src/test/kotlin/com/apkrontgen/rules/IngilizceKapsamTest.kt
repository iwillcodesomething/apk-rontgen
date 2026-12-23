package com.apkrontgen.rules

import com.apkrontgen.core.i18n.Tr
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * V26: İngilizce rapor kapsamı. Her fikstürün İngilizce raporunda kuraldan, kalıptan ve birleşimden gelen metinler
 * İngilizce olmalı (çevirisi unutulmuş yeni kural yakalanır). Kanıt metinleri (dizgi, sınıf adı) bu denetime girmez.
 */
class IngilizceKapsamTest {
    @AfterTest fun reset() { Tr.lang = "tr" }

    private val turkish = Regex("[çğıöşüÇĞİÖŞÜ]")
    private val dirs = listOf("olcum-sdk", "kalip2", "kalip", "gercek", "olcum", "sentetik")

    private fun all(): List<String> = dirs.flatMap { d ->
        File(Fixtures.dir, d).listFiles { f -> f.name.endsWith(".facts.json") }.orEmpty().map { "$d/${it.name}" }
    }.sorted()

    @Test
    fun everyRuleHasEnglishText() {
        Tr.lang = "en"
        val en = RuleSet.load(ClasspathRuleSource)
        val bad = mutableListOf<String>()
        for (path in all()) {
            val r = ReportBuilder.build(Fixtures.load(path), en)
            r.findings.forEach { f ->
                listOf(f.title, f.description, f.advice).forEach { if (turkish.containsMatchIn(it)) bad += "${f.ruleId}: $it" }
            }
            r.patterns.forEach { p -> listOf(p.title, p.description).forEach { if (turkish.containsMatchIn(it)) bad += "${p.id}: $it" } }
            r.combos.forEach { c -> listOf(c.title, c.description).forEach { if (turkish.containsMatchIn(it)) bad += "${c.id}: $it" } }
            ReportText.plain(r, "2026-12-23", "test").lines().map { it.replace("APK Röntgen", "") }.filter { turkish.containsMatchIn(it) }
                .filterNot { line -> r.findings.any { f -> f.evidence.any { e -> e.value.isNotEmpty() && e.value in line } } || r.facts.manifest.label?.let { it in line } == true }
                .forEach { bad += "metin($path): $it" }
        }
        assertTrue(bad.isEmpty(), bad.distinct().take(20).joinToString("\n"))
    }
}
