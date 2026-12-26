package com.apkrontgen.rules.arac

import com.apkrontgen.rules.Fixtures
import com.apkrontgen.rules.ReportBuilder
import com.apkrontgen.rules.RiskLevel
import com.apkrontgen.rules.RuleJson
import com.apkrontgen.rules.RuleSet
import com.apkrontgen.rules.ScoreModel
import com.apkrontgen.rules.ScoreModelFile
import java.io.File
import kotlin.test.Test

/**
 * Geliştirme aracı (V31): üç temiz küme ve zararlı fikstürlerde Yüksek+ sayıları; -Dadim=çıktı ile çalışır.
 * -Dmodel=yol verilirse o puan modeli kullanılır (adım adım ölçüm). Ayrıca kanıt kapısı (49) kapalıyken aynı sayılar.
 */
class OlcumAdimTest {
    private val sets = linkedMapOf(
        "google" to listOf("ayrik/temiz-google"), "aosp" to listOf("ayrik/temiz-aosp"), "k3" to listOf("ayrik/temiz-k3"),
    )
    private val malicious = listOf("kalip", "kalip2") to listOf("sentetik/tehlikeli", "sentetik/riskli")

    @Test
    fun adim() {
        val out = System.getProperty("adim") ?: return
        val modelFile = File(System.getProperty("model") ?: "data/rules/puan-modeli.json")
        val m = RuleJson.json.decodeFromString(ScoreModelFile.serializer(), modelFile.readText())
        val base = Fixtures.ruleSet
        fun set(model: ScoreModelFile) = RuleSet(base.version, base.rules, base.domainLists, base.trackerList, ScoreModel(model), base.libraryPrefixes)
        val variants = linkedMapOf("model" to set(m), "kapisiz" to set(m.copy(evidenceGateCap = null)))
        val sb = StringBuilder()
        for ((vn, rs) in variants) {
            sb.append("[$vn]\n")
            for ((name, dirs) in sets) {
                val files = dirs.flatMap { d -> File(Fixtures.dir, d).listFiles { f -> f.name.endsWith(".facts.json") }!!.map { "$d/${it.name}" } }
                val hi = files.map { it to ReportBuilder.build(Fixtures.load(it), rs) }.filter { it.second.level >= RiskLevel.HIGH }
                sb.append("$name\t${hi.size}/${files.size}\t${hi.map { it.first.substringAfterLast('/').removeSuffix(".facts.json") + "=" + it.second.score }}\n")
                // V32: "izleme yetkileri bir arada" başlığını alan temiz uygulamalar (bilgi; puanı etkilemez).
                val mon = files.filter { com.apkrontgen.rules.Advisor.monitoringCombination(ReportBuilder.build(Fixtures.load(it), rs).findings, ReportBuilder.build(Fixtures.load(it), rs).patterns).isNotEmpty() }
                sb.append("  izleme başlığı: ${mon.size}/${files.size}\n")
            }
            val mf = malicious.first.flatMap { d -> File(Fixtures.dir, d).listFiles { f -> f.name.endsWith(".facts.json") }!!.map { "$d/${it.name}" } } +
                malicious.second.map { "$it.facts.json" }
            val r = mf.map { it.removeSuffix(".facts.json") to ReportBuilder.build(Fixtures.load(it), rs) }
            sb.append("zararlı\tYüksek+ ${r.count { it.second.level >= RiskLevel.HIGH }}/${r.size}\tOrta-altı ${r.count { it.second.level < RiskLevel.MEDIUM }}\n")
            r.sortedBy { it.first }.forEach { (n, rep) -> sb.append("  $n\t${rep.score}\t${rep.level}\t${rep.patterns.map { p -> p.id }}\n") }
        }
        File(out).writeText(sb.toString())
    }
}
