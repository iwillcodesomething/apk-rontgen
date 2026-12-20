package com.apkrontgen.rules

import com.apkrontgen.core.model.ApkFacts

enum class RiskLevel(val label: String) { LOW("Düşük"), MEDIUM("Orta"), HIGH("Yüksek"), VERY_HIGH("Çok yüksek") }

/** "Ne yapmalısın" bölümü: seviyeye ve kritik bulgulara göre somut adımlar. */
data class Verdict(
    val headline: String,
    val summary: String,
    val steps: List<String>,
    /** Kurulursa vermemesi gereken izinlerin sade adları. */
    val permissionsToDeny: List<String>,
    val suggestIsolation: Boolean,
)

/** Analiz raporu: olgular + bulgular + puan. Rapor hiçbir zaman "kesin güvenli" demez. */
data class Report(
    val facts: ApkFacts,
    val findings: List<Finding>,
    val trackers: List<DetectedTracker> = emptyList(),
    /** 0–100 risk puanı. */
    val score: Int,
    val level: RiskLevel,
    val scoreIsProvisional: Boolean,
    val rulesVersion: String,
    val limitations: List<String>,
    val contributions: List<Contribution> = emptyList(),
    val combos: List<ComboHit> = emptyList(),
    val floorReason: String? = null,
    val verdict: Verdict? = null,
    val scoreModelVersion: String? = null,
)

object ReportBuilder {
    /** Statik analizin sınırları: her raporda gösterilir (değişmez kural 3). */
    val LIMITATIONS = listOf(
        "Bu rapor dosyayı çalıştırmadan, yalnızca içine bakarak hazırlanır (statik analiz).",
        "Uygulamanın kurulduktan sonra internetten indireceği kod veya dosyalar görülemez.",
        "Şifrelenmiş veya paketlenmiş (gizlenmiş) kod içeriği görülemez.",
        "Yerel (C/C++) kütüphanelerin ve APK içine gömülü ek dosyaların içi incelenmez.",
        "Bulgu çıkmaması uygulamanın kesin güvenli olduğu anlamına gelmez.",
    )

    fun build(facts: ApkFacts, ruleSet: RuleSet): Report {
        val trackers = ruleSet.engine.detectTrackers(facts)
        val findings = ruleSet.engine.evaluate(facts, trackers)
        val model = ruleSet.scoreModel
        if (model == null) {
            val score = provisionalScore(findings)
            return Report(facts, findings, trackers, score, levelOf(score), true, ruleSet.version, LIMITATIONS)
        }
        val r = model.score(findings)
        val level = levelOf(r.score)
        return Report(
            facts = facts,
            findings = findings,
            trackers = trackers,
            score = r.score,
            level = level,
            scoreIsProvisional = false,
            rulesVersion = ruleSet.version,
            limitations = LIMITATIONS,
            contributions = r.contributions,
            combos = r.combos,
            floorReason = r.floorReason,
            verdict = Advisor.verdict(level, findings, r.combos),
            scoreModelVersion = model.version,
        )
    }

    /** V1–V3 geçici doygun toplam (model dosyası yoksa yedek). */
    fun provisionalScore(findings: List<Finding>): Int {
        val sum = findings.sumOf { it.weight }.toDouble()
        return (100 * (1 - kotlin.math.exp(-sum / 60.0))).toInt().coerceIn(0, 100)
    }

    fun levelOf(score: Int): RiskLevel = when {
        score >= 75 -> RiskLevel.VERY_HIGH
        score >= 50 -> RiskLevel.HIGH
        score >= 20 -> RiskLevel.MEDIUM
        else -> RiskLevel.LOW
    }
}

/** Seviye ve bulgulara göre sade Türkçe öneri üretir. "Virüs var/yok" demez. */
object Advisor {
    /** Bulgu → kullanıcının izin ekranında göreceği sade ad. */
    private val PERMISSION_NAMES = linkedMapOf(
        "PERM_SMS" to "SMS", "PERM_CALL_LOG" to "Arama kayıtları ve telefon", "PERM_CONTACTS" to "Kişiler (rehber)",
        "PERM_LOCATION" to "Konum", "PERM_BACKGROUND_LOCATION" to "Konum (her zaman)", "PERM_MICROPHONE" to "Mikrofon",
        "PERM_CAMERA" to "Kamera", "PERM_PHONE_STATE" to "Telefon", "PERM_SENSORS" to "Vücut sensörleri / fiziksel etkinlik",
        "PERM_ALL_FILES" to "Tüm dosyalara erişim", "PERM_USAGE_STATS" to "Kullanım erişimi",
        "PERM_OVERLAY" to "Diğer uygulamaların üzerinde göster", "PERM_INSTALL_PACKAGES" to "Bilinmeyen uygulamaları yükle",
        "COMP_ACCESSIBILITY" to "Erişilebilirlik", "COMP_DEVICE_ADMIN" to "Cihaz yöneticisi",
        "COMP_NOTIFICATION_LISTENER" to "Bildirim erişimi", "COMP_VPN" to "VPN bağlantısı", "CODE_SCREEN_CAPTURE" to "Ekran kaydı / paylaşımı",
    )

    fun verdict(level: RiskLevel, findings: List<Finding>, combos: List<ComboHit>): Verdict {
        val ids = findings.map { it.ruleId }.toSet()
        val deny = PERMISSION_NAMES.filterKeys { it in ids }.values.toList()
        val integrity = ids.any { it in setOf("SIG_NOT_VERIFIED", "SIG_NONE") }
        val steps = mutableListOf<String>()
        val (headline, summary, isolate) = when (level) {
            RiskLevel.VERY_HIGH -> Triple(
                "Kurmanızı önermiyoruz",
                "Bu dosyada ciddi risk işaretleri var. Kurarsanız kişisel verileriniz veya telefonunuzun kontrolü tehlikeye girebilir.",
                !integrity,
            )
            RiskLevel.HIGH -> Triple(
                "Kurmadan önce iyi düşünün",
                "Bu dosyada önemli risk işaretleri var. Gerçekten ihtiyacınız varsa ana telefon alanınız yerine yalıtılmış bir alanda kullanın.",
                true,
            )
            RiskLevel.MEDIUM -> Triple(
                "Dikkatli kurulabilir",
                "Bazı riskli özellikler var. Kurarsanız aşağıdaki adımlara uyun.",
                false,
            )
            RiskLevel.LOW -> Triple(
                "Belirgin bir risk işareti görülmedi",
                "Bu, uygulamanın kesin güvenli olduğu anlamına gelmez; yalnızca bu incelemede önemli bir işaret çıkmadı.",
                false,
            )
        }
        if (integrity) steps += "Dosyayı kurmayın; bozuk veya değiştirilmiş olabilir. Resmi kaynaktan yeniden indirin."
        if (level >= RiskLevel.HIGH && !integrity) {
            steps += "Uygulamanın resmi mağazada veya geliştiricinin resmi sitesinde olup olmadığını kontrol edin; varsa oradan kurun."
        }
        if (isolate) steps += "Mutlaka kullanmanız gerekiyorsa yalıtılmış bir profilde (iş profili / Güvenli Klasör) kurun."
        if ("CODE_REMOTE_INSTALL" in ids || "PERM_INSTALL_PACKAGES" in ids) {
            steps += "Uygulamanın içinden gelen \"güncelleme\" ve \"kur\" isteklerini onaylamayın."
        }
        if (deny.isNotEmpty()) steps += "Kurarsanız şu izinleri vermeyin: ${deny.joinToString()}."
        if (ids.any { it.startsWith("NET_") || it == "WEB_JS_BRIDGE" }) {
            steps += "Ortak Wi-Fi ağlarında kullanmayın ve uygulamada şifre veya kart bilgisi girmeyin."
        }
        if (ids.any { it.startsWith("TRK_") || it == "PERM_AD_ID" }) steps += "Ayarlar > Gizlilik > Reklamlar bölümünden reklam kimliğinizi silin."
        if (combos.any { it.id == "COMBO_BANKER" }) {
            steps += "Bu uygulama kuruluyken bankacılık işlemi yapmayın; şüphelenirseniz kaldırın ve bankanızı arayın."
        }
        if (level == RiskLevel.LOW) steps += "İzin isteklerini yine de okuyun; uygulamanın işine yaramayan izinleri vermeyin."
        return Verdict(headline, summary, steps.distinct(), deny, isolate)
    }
}
