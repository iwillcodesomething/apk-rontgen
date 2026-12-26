package com.apkrontgen.rules

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V19: açıklanabilir rapor. Kalıp yakalanan örneklerde zincir eksiksiz; "kesin güvenli" hiçbir yerde yok. */
class ExplanationTest {
    private fun root(): File = Fixtures.dir.absoluteFile.parentFile
    private fun reportOf(f: File): Report = ReportBuilder.build(com.apkrontgen.core.model.FactsJson.decode(f.readText()), Fixtures.ruleSet)
    private fun all(dir: String) = File(Fixtures.dir, dir).listFiles { f -> f.name.endsWith(".facts.json") }!!.sorted()

    @Test
    fun patternSamplesHaveCompleteChain() {
        val files = all("kalip")
        assertTrue(files.size >= 5)
        // V30: kalıp yalnızca kötü niyet işareti olan fikstürlerde (V30Beklenti); diğerleri gösterge temelli açıklanır.
        files.filter { "kalip/" + it.name.removeSuffix(".facts.json") in V30Beklenti.yuksek }.forEach { f ->
            val r = reportOf(f)
            val ex = r.explanation
            assertEquals(Explanation.Basis.PATTERN, ex.basis, f.name)
            assertEquals(r.patterns.map { it.id }, ex.reasons.map { it.id }, f.name)
            ex.reasons.forEach { reason ->
                val hit = r.patterns.first { it.id == reason.id }
                assertEquals(hit.ruleIds.toSet(), reason.steps.map { it.ruleId }.toSet(), "${f.name}/${reason.id}: her dayanak bulgu zincirde")
                reason.steps.forEach { s ->
                    assertTrue(s.evidence.isNotEmpty(), "${f.name}/${s.ruleId}: kanıtsız adım")
                    assertTrue(s.evidence.all { it.source.isNotBlank() && it.value.isNotBlank() })
                    assertTrue(s.why.isNotBlank())
                }
            }
            assertTrue(r.patterns.first().title in ex.verdictLine, f.name)
            val text = ReportText.plain(r, "t", "x")
            val head = text.substringBefore("Risk puanı:").substringBefore("Risk score:")
            ex.reasons.forEach { assertTrue(it.title in head, "${f.name}: zincir raporun başında") }
        }
    }

    @Test
    fun cleanAppsGetHonestCaveat() {
        all("gercek").forEach { f ->
            val ex = reportOf(f).explanation
            assertTrue(ex.basis != Explanation.Basis.PATTERN, f.name)
            assertTrue(ex.caveat.isNotBlank())
        }
    }

    @Test
    fun noSafetyGuaranteeAnywhere() {
        val banned = listOf("kesin güvenli", "definitely safe", "completely safe", "virüs yok", "virus free", "%100 güvenli", "100% safe")
        val files = all("kalip") + all("gercek") + all("sentetik")
        val texts = files.flatMap { f ->
            val r = reportOf(f)
            listOf(ReportText.plain(r, "t", "x"), r.explanation.toString())
        }
        texts.forEach { s -> banned.forEach { b -> assertTrue(!s.contains(b, ignoreCase = true), "Yasak ifade: $b") } }
        // Kaynak dosyalardaki kullanıcıya görünen metinler.
        // Testler yasak ifadeyi denetlemek için adıyla yazar; yalnızca uygulama kaynakları taranır.
        val src = File(root(), "app/src").walkTopDown().filter { (it.extension == "kt" || it.extension == "xml") && "/src/test" !in it.invariantSeparatorsPath } +
            File(root(), "rules/src/main").walkTopDown().filter { it.extension == "kt" || it.extension == "json" }
        src.forEach { f ->
            f.readLines().filter { "t(\"" in it || "Text(" in it || "\"title\"" in it || "\"description\"" in it }.forEach { line ->
                banned.forEach { b -> assertTrue(!line.contains(b, ignoreCase = true), "Yasak ifade ${f.name}: $line") }
            }
        }
    }
}
