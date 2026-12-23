package com.apkrontgen.rules

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/**
 * V10: yanlış pozitif ölçümü. Örnekler fikstürlerden (ApkFacts JSON) veya cihazdan dışa aktarılan
 * tarama özetlerinden gelir; puan, bulgu kimliklerinden kural ağırlıklarıyla yeniden hesaplanır.
 * Böylece ağırlık değişiklikleri, APK'ler yeniden taranmadan aynı küme üzerinde karşılaştırılabilir.
 */
object Measurement {
    enum class Expected { CLEAN, RISKY, MALICIOUS, UNKNOWN }

    /** Cihazdan "ölçüm için dışa aktar" ile gelen tek satır (JSON Lines). */
    @Serializable
    data class DeviceRecord(
        val summary: ScanSummary,
        /** Yükleyici paket (ör. com.android.vending = Play Store); bilinmiyorsa null. */
        val installer: String? = null,
        val system: Boolean = false,
    )

    data class Sample(val name: String, val expected: Expected, val findingIds: Set<String>, val source: String, val uncertain: Set<String> = emptySet())

    data class Row(val sample: Sample, val score: Int, val level: RiskLevel, val top: List<String>)

    data class Summary(
        val rows: List<Row>,
        val cleanCount: Int,
        val cleanHighRate: Double,
        val maliciousCount: Int,
        val maliciousBelowMediumRate: Double,
        /** Temiz kümede en çok puan getiren kurallar (kural → toplam puan). */
        val cleanContributors: List<Pair<String, Double>>,
    )

    /** Bulgu kimliklerinden puan: kuralın ağırlığı, kategorisi ve önem seviyesi kural dosyasından alınır. */
    fun replay(ids: Set<String>, ruleSet: RuleSet, model: ScoreModel = requireNotNull(ruleSet.scoreModel), uncertain: Set<String> = emptySet()): ScoreResult {
        val byId = ruleSet.rules.associateBy { it.id }
        val findings = ids.mapNotNull { byId[it] }.map { r ->
            // V22: kaynağı karartılmış kütüphane kodu olabilen bulgu yarım ağırlıkla (rapordaki gibi).
            val w = if (r.id in uncertain) (r.weight + 1) / 2 else r.weight
            Finding(r.id, r.title, r.description, r.advice, w, Severity.fromWeight(w), r.category, emptyList(), uncertainOrigin = r.id in uncertain)
        }
        return model.score(findings)
    }

    /** Cihaz kaydından beklenen etiket: Play Store'dan veya sistemle gelen uygulamalar "temiz" kabul edilir. */
    fun expectedOf(r: DeviceRecord): Expected = when {
        r.system -> Expected.CLEAN
        r.installer == "com.android.vending" -> Expected.CLEAN
        r.installer == "com.sec.android.app.samsungapps" -> Expected.CLEAN
        else -> Expected.UNKNOWN
    }

    fun measure(samples: List<Sample>, ruleSet: RuleSet, model: ScoreModel = requireNotNull(ruleSet.scoreModel)): Summary {
        val contrib = HashMap<String, Double>()
        val rows = samples.map { s ->
            val r = replay(s.findingIds, ruleSet, model, s.uncertain)
            if (s.expected == Expected.CLEAN) r.contributions.forEach { c -> contrib[c.ruleId] = (contrib[c.ruleId] ?: 0.0) + c.points }
            Row(s, r.score, ReportBuilder.levelOf(r.score), r.contributions.take(3).map { "${it.ruleId} (${it.points.roundToInt()})" })
        }
        val clean = rows.filter { it.sample.expected == Expected.CLEAN }
        val mal = rows.filter { it.sample.expected == Expected.MALICIOUS }
        return Summary(
            rows = rows.sortedWith(compareBy<Row> { it.sample.expected }.thenByDescending { it.score }),
            cleanCount = clean.size,
            cleanHighRate = rate(clean.count { it.level >= RiskLevel.HIGH }, clean.size),
            maliciousCount = mal.size,
            maliciousBelowMediumRate = rate(mal.count { it.level < RiskLevel.MEDIUM }, mal.size),
            cleanContributors = contrib.entries.sortedByDescending { it.value }.take(10).map { it.key to it.value },
        )
    }

    private fun rate(n: Int, of: Int) = if (of == 0) 0.0 else n.toDouble() / of

    /** docs/olcum.md için Markdown tablo. */
    fun markdown(s: Summary, title: String): String = buildString {
        append("## ").append(title).append("\n\n")
        append("| Örnek | Kaynak | Beklenen | Puan | Seviye | En çok katkı |\n|---|---|---|---|---|---|\n")
        s.rows.forEach { r ->
            append("| ${r.sample.name} | ${r.sample.source} | ${r.sample.expected} | ${r.score} | ${r.level.name} | ${r.top.joinToString()} |\n")
        }
        append("\n")
        append("- Temiz küme: ${s.cleanCount} örnek, yüksek/çok yüksek oranı **%${pct(s.cleanHighRate)}** (hedef < %5)\n")
        append("- Zararlı küme: ${s.maliciousCount} örnek, orta altı oranı **%${pct(s.maliciousBelowMediumRate)}** (hedef < %10)\n")
        if (s.cleanContributors.isNotEmpty())
            append("- Temiz kümede en çok puan getiren kurallar: " + s.cleanContributors.joinToString { "${it.first} (${it.second.roundToInt()})" } + "\n")
    }

    private fun pct(d: Double) = (d * 1000).roundToInt() / 10.0
}
