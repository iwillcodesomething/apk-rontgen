package com.apkrontgen.rules

import com.apkrontgen.core.model.ApkFacts
import com.apkrontgen.core.i18n.t

enum class RiskLevel(private val tr: String, private val en: String) {
    LOW("Düşük", "Low"), MEDIUM("Orta", "Medium"), HIGH("Yüksek", "High"), VERY_HIGH("Çok yüksek", "Very high");

    val label: String get() = t(tr, en)
}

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
    val LIMITATIONS: List<String>
        get() = listOf(
            t("Bu rapor dosyayı çalıştırmadan, yalnızca içine bakarak hazırlanır (statik analiz).",
                "This report is made by looking inside the file without running it (static analysis)."),
            t("Uygulamanın kurulduktan sonra internetten indireceği kod veya dosyalar görülemez.",
                "Code or files the app downloads from the internet after install can't be seen."),
            t("Şifrelenmiş veya paketlenmiş (gizlenmiş) kod içeriği görülemez.",
                "Encrypted or packed (hidden) code can't be seen."),
            t("Yerel (C/C++) kütüphanelerin ve APK içine gömülü ek dosyaların içi incelenmez.",
                "Native (C/C++) libraries and extra files embedded in the APK aren't inspected."),
            t("Bulgu çıkmaması uygulamanın kesin güvenli olduğu anlamına gelmez.",
                "No findings doesn't mean the app is definitely safe."),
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
    private val PERMISSION_NAMES: Map<String, String>
        get() = linkedMapOf(
            "PERM_SMS" to "SMS", "PERM_CALL_LOG" to t("Arama kayıtları ve telefon", "Call logs and phone"),
            "PERM_CONTACTS" to t("Kişiler (rehber)", "Contacts"),
            "PERM_LOCATION" to t("Konum", "Location"), "PERM_BACKGROUND_LOCATION" to t("Konum (her zaman)", "Location (all the time)"),
            "PERM_MICROPHONE" to t("Mikrofon", "Microphone"),
            "PERM_CAMERA" to t("Kamera", "Camera"), "PERM_PHONE_STATE" to t("Telefon", "Phone"),
            "PERM_SENSORS" to t("Vücut sensörleri / fiziksel etkinlik", "Body sensors / physical activity"),
            "PERM_ALL_FILES" to t("Tüm dosyalara erişim", "All files access"), "PERM_USAGE_STATS" to t("Kullanım erişimi", "Usage access"),
            "PERM_OVERLAY" to t("Diğer uygulamaların üzerinde göster", "Display over other apps"),
            "PERM_INSTALL_PACKAGES" to t("Bilinmeyen uygulamaları yükle", "Install unknown apps"),
            "COMP_ACCESSIBILITY" to t("Erişilebilirlik", "Accessibility"), "COMP_DEVICE_ADMIN" to t("Cihaz yöneticisi", "Device admin"),
            "COMP_NOTIFICATION_LISTENER" to t("Bildirim erişimi", "Notification access"), "COMP_VPN" to t("VPN bağlantısı", "VPN connection"),
            "CODE_SCREEN_CAPTURE" to t("Ekran kaydı / paylaşımı", "Screen recording / sharing"),
        )

    fun verdict(level: RiskLevel, findings: List<Finding>, combos: List<ComboHit>): Verdict {
        val ids = findings.map { it.ruleId }.toSet()
        val deny = PERMISSION_NAMES.filterKeys { it in ids }.values.toList()
        val integrity = ids.any { it in setOf("SIG_NOT_VERIFIED", "SIG_NONE") }
        val steps = mutableListOf<String>()
        val (headline, summary, isolate) = when (level) {
            RiskLevel.VERY_HIGH -> Triple(
                t("Kurmanızı önermiyoruz", "We don't recommend installing it"),
                t("Bu dosyada ciddi risk işaretleri var. Kurarsanız kişisel verileriniz veya telefonunuzun kontrolü tehlikeye girebilir.", "This file has serious risk signs. If you install it, your personal data or control of your phone could be at risk."),
                !integrity,
            )
            RiskLevel.HIGH -> Triple(
                t("Kurmadan önce iyi düşünün", "Think carefully before installing"),
                t("Bu dosyada önemli risk işaretleri var. Gerçekten ihtiyacınız varsa ana telefon alanınız yerine yalıtılmış bir alanda kullanın.", "This file has significant risk signs. If you really need it, use it in an isolated space instead of your main phone space."),
                true,
            )
            RiskLevel.MEDIUM -> Triple(
                t("Dikkatli kurulabilir", "Can be installed with care"),
                t("Bazı riskli özellikler var. Kurarsanız aşağıdaki adımlara uyun.", "It has some risky features. If you install it, follow the steps below."),
                false,
            )
            RiskLevel.LOW -> Triple(
                t("Belirgin bir risk işareti görülmedi", "No clear risk signs found"),
                t("Bu, uygulamanın kesin güvenli olduğu anlamına gelmez; yalnızca bu incelemede önemli bir işaret çıkmadı.", "This doesn't mean the app is definitely safe; only that this check found no significant signs."),
                false,
            )
        }
        if (integrity) steps += t("Dosyayı kurmayın; bozuk veya değiştirilmiş olabilir. Resmi kaynaktan yeniden indirin.", "Don't install the file; it may be damaged or modified. Download it again from the official source.")
        if (level >= RiskLevel.HIGH && !integrity) {
            steps += t("Uygulamanın resmi mağazada veya geliştiricinin resmi sitesinde olup olmadığını kontrol edin; varsa oradan kurun.", "Check whether the app is in the official store or on the developer's official site; if it is, install it from there.")
        }
        if (isolate) steps += t("Mutlaka kullanmanız gerekiyorsa yalıtılmış bir profilde (iş profili / Güvenli Klasör) kurun.", "If you really must use it, install it in an isolated profile (work profile / Secure Folder).")
        if ("CODE_REMOTE_INSTALL" in ids || "PERM_INSTALL_PACKAGES" in ids) {
            steps += t("Uygulamanın içinden gelen \"güncelleme\" ve \"kur\" isteklerini onaylamayın.", "Don't approve \"update\" or \"install\" requests coming from inside the app.")
        }
        if (deny.isNotEmpty()) steps += t("Kurarsanız şu izinleri vermeyin: ${deny.joinToString()}.", "If you install it, don't grant these permissions: ${deny.joinToString()}.")
        if (ids.any { it.startsWith("NET_") || it == "WEB_JS_BRIDGE" }) {
            steps += t("Ortak Wi-Fi ağlarında kullanmayın ve uygulamada şifre veya kart bilgisi girmeyin.", "Don't use it on public Wi-Fi networks, and don't enter passwords or card details in the app.")
        }
        if (ids.any { it.startsWith("TRK_") || it == "PERM_AD_ID" }) steps += t("Ayarlar > Gizlilik > Reklamlar bölümünden reklam kimliğinizi silin.", "Delete your advertising ID in Settings > Privacy > Ads.")
        if (combos.any { it.id == "COMBO_BANKER" }) {
            steps += t("Bu uygulama kuruluyken bankacılık işlemi yapmayın; şüphelenirseniz kaldırın ve bankanızı arayın.", "Don't do any banking while this app is installed; if you're suspicious, uninstall it and call your bank.")
        }
        if (level == RiskLevel.LOW) steps += t("İzin isteklerini yine de okuyun; uygulamanın işine yaramayan izinleri vermeyin.", "Still read permission requests; don't grant permissions the app doesn't need.")
        return Verdict(headline, summary, steps.distinct(), deny, isolate)
    }
}
