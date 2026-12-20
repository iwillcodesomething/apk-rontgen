package com.apkrontgen.rules

import com.apkrontgen.core.model.ApkFacts
import kotlin.math.exp
import kotlin.math.roundToInt

enum class RiskLevel(val label: String) { LOW("Düşük"), MEDIUM("Orta"), HIGH("Yüksek"), VERY_HIGH("Çok yüksek") }

/** Analiz raporu: olgular + bulgular + puan. Rapor hiçbir zaman "kesin güvenli" demez. */
data class Report(
    val facts: ApkFacts,
    val findings: List<Finding>,
    val trackers: List<DetectedTracker> = emptyList(),
    /** 0–100. V1'de geçici model (bkz. [ReportBuilder.provisionalScore]); V4'te gerçek model. */
    val score: Int,
    val level: RiskLevel,
    val scoreIsProvisional: Boolean,
    val rulesVersion: String,
    val limitations: List<String>,
)

object ReportBuilder {
    /** Statik analizin sınırları: her raporda gösterilir (değişmez kural 3). */
    val LIMITATIONS = listOf(
        "Bu rapor dosyayı çalıştırmadan, yalnızca içine bakarak hazırlanır (statik analiz).",
        "Uygulamanın kurulduktan sonra internetten indireceği kod veya dosyalar görülemez.",
        "Şifrelenmiş veya paketlenmiş (gizlenmiş) kod içeriği görülemez.",
        "Bulgu çıkmaması uygulamanın kesin güvenli olduğu anlamına gelmez.",
        "Yerel (C/C++) kütüphanelerin ve APK içine gömülü ek dosyaların içi incelenmez.",
    )

    fun build(facts: ApkFacts, ruleSet: RuleSet): Report {
        val trackers = ruleSet.engine.detectTrackers(facts)
        val findings = ruleSet.engine.evaluate(facts, trackers)
        val score = provisionalScore(findings)
        return Report(
            facts = facts,
            findings = findings,
            trackers = trackers,
            score = score,
            level = levelOf(score),
            scoreIsProvisional = true,
            rulesVersion = ruleSet.version,
            limitations = LIMITATIONS,
        )
    }

    /** Geçici doygun toplam: 100·(1−e^(−Σağırlık/60)). Çok bulgu puanı 100'e yaklaştırır ama aşmaz. */
    fun provisionalScore(findings: List<Finding>): Int {
        val sum = findings.sumOf { it.weight }.toDouble()
        return (100 * (1 - exp(-sum / 60.0))).roundToInt().coerceIn(0, 100)
    }

    fun levelOf(score: Int): RiskLevel = when {
        score >= 75 -> RiskLevel.VERY_HIGH
        score >= 50 -> RiskLevel.HIGH
        score >= 20 -> RiskLevel.MEDIUM
        else -> RiskLevel.LOW
    }
}
