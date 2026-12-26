package com.apkrontgen.rules

import com.apkrontgen.core.model.ApkFacts
import com.apkrontgen.core.i18n.t

enum class RiskLevel(private val tr: String, private val en: String) {
    LOW("Düşük", "Low"), MEDIUM("Orta", "Medium"), HIGH("Yüksek", "High"), VERY_HIGH("Çok yüksek", "Very high");

    val label: String get() = t(tr, en)
}

/**
 * V12: Raporun bağlamı. Kurulum kaynağı yalnızca bilgi satırı ve öneri dili için kullanılır;
 * puanı hiçbir zaman değiştirmez (Ekrem: "playden kurulması otomatikman düşürmemeli riski").
 */
data class ScanContext(
    /** Telefonda kurulu bir uygulama mı (true) yoksa kurulmamış bir APK dosyası mı. */
    val installed: Boolean = false,
    /** Kuran uygulamanın paket adı (ör. com.android.vending), bilinmiyorsa null. */
    val installerPackage: String? = null,
) {
    val installerLabel: String?
        get() = when (installerPackage) {
            null -> null
            "com.android.vending" -> "Google Play Store"
            "com.sec.android.app.samsungapps" -> "Galaxy Store"
            "com.huawei.appmarket" -> "Huawei AppGallery"
            "org.fdroid.fdroid" -> "F-Droid"
            "com.amazon.venezia" -> "Amazon Appstore"
            "com.google.android.packageinstaller", "com.android.packageinstaller", "com.samsung.android.packageinstaller" ->
                t("dosyadan kurulum (paket yükleyici)", "installed from a file (package installer)")
            else -> installerPackage
        }
    val fromStore: Boolean
        get() = installerPackage in setOf("com.android.vending", "com.sec.android.app.samsungapps", "com.huawei.appmarket", "org.fdroid.fdroid", "com.amazon.venezia")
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
    val context: ScanContext = ScanContext(),
    /** V15: eşleşen zararlı davranış kalıpları. */
    val patterns: List<PatternHit> = emptyList(),
) {
    /** Zararlı yazılım belirtileri (puanı belirleyen bulgular). */
    val indicators: List<Finding> get() = findings.filter { !it.informational }
    /** Gizlilik notları: sıradan izinler, takipçiler, WebView, şifresiz bağlantı… */
    val privacyNotes: List<Finding> get() = findings.filter { it.informational }
    /** V19: karar → gerekçe → bulgu → kanıt zinciri (ekran ve paylaşılan rapor aynı zinciri kullanır). */
    val explanation: Explanation get() = Explainer.explain(this)
    /** Kurulum kaynağı bilgi satırı (puanı etkilemez). */
    val installSourceNote: String?
        get() = context.installerLabel?.let { t("Kurulum kaynağı: $it. Bu bilgi puanı etkilemez.", "Install source: $it. This doesn't affect the score.") }
}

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
            t("Bulgu çıkmaması uygulamanın zararsız olduğunu kanıtlamaz.",
                "No findings doesn't prove the app is harmless."),
        )

    fun build(facts: ApkFacts, ruleSet: RuleSet, context: ScanContext = ScanContext()): Report {
        val trackers = ruleSet.engine.detectTrackers(facts)
        val model = ruleSet.scoreModel
        val findings = ruleSet.engine.evaluate(facts, trackers).map { f ->
            if (model?.isInformational(f.ruleId) == true) f.copy(informational = true) else f
        }.sortedWith(compareBy<Finding> { it.informational }.thenByDescending { it.weight }.thenBy { it.ruleId })
        if (model == null) {
            val score = provisionalScore(findings)
            return Report(facts, findings, trackers, score, levelOf(score), true, ruleSet.version, LIMITATIONS, context = context)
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
            verdict = Advisor.verdict(level, findings, r.combos, context, r.patterns),
            scoreModelVersion = model.version,
            context = context,
            patterns = r.patterns,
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
            "PERM_SMS" to "SMS", "PERM_SMS_SEND" to "SMS", "PERM_CALL_LOG" to t("Arama kayıtları ve telefon", "Call logs and phone"),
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

    /** V32: birlikte görüldüğünde geniş izleme imkânı veren yetkiler (kanıt değil; yalnızca raporun dili için). */
    private val MONITORING: Map<String, String>
        get() = linkedMapOf(
            "PERM_SMS" to t("SMS okuma", "reading SMS"), "PERM_SMS_SEND" to t("SMS gönderme", "sending SMS"),
            "PERM_CALL_LOG" to t("arama geçmişi", "call history"), "PERM_CONTACTS" to t("rehber", "contacts"),
            "PERM_BACKGROUND_LOCATION" to t("arka planda konum", "background location"), "PERM_MICROPHONE" to t("mikrofon", "microphone"),
            "PERM_CAMERA" to t("kamera", "camera"), "COMP_NOTIFICATION_LISTENER" to t("tüm bildirimleri okuma", "reading all notifications"),
            "COMP_ACCESSIBILITY" to t("ekranı okuma ve dokunma (erişilebilirlik)", "reading and tapping the screen (accessibility)"),
            "CODE_SCREEN_CAPTURE" to t("ekran kaydı", "screen recording"),
        )

    /** V32: kalıp yokken en az bu kadar izleme yetkisi birleşirse rapor bunu açıkça söyler (puan değişmez). */
    const val MONITORING_MIN = 5

    /** Kalıp ve kötü niyet kanıtı yokken birleşen izleme yetkileri (sade adlarıyla); yoksa boş. */
    fun monitoringCombination(findings: List<Finding>, patterns: List<PatternHit>): List<String> {
        if (patterns.isNotEmpty()) return emptyList()
        val ids = findings.filter { !it.uncertainOrigin }.map { it.ruleId }.toSet()
        val names = MONITORING.filterKeys { it in ids }.values.distinct()
        return if (names.size >= MONITORING_MIN) names else emptyList()
    }

    /**
     * V12: Öneri zararlı yazılım belirtilerine göre verilir. Belirti yoksa (Düşük/Orta) "kurmayın", yalıtma veya
     * internetsiz çalıştırma önerilmez; izinler gizlilik notu olarak kısa bir hatırlatmayla geçer.
     * Kurulu uygulama ile kurulmamış dosya için dil farklıdır; kurulum kaynağı puanı değiştirmez.
     */
    fun verdict(level: RiskLevel, findings: List<Finding>, combos: List<ComboHit>, ctx: ScanContext = ScanContext(), patterns: List<PatternHit> = emptyList()): Verdict {
        val ids = findings.map { it.ruleId }.toSet()
        val indicatorIds = findings.filter { !it.informational }.map { it.ruleId }.toSet()
        val integrity = ids.any { it in setOf("SIG_NOT_VERIFIED", "SIG_NONE") }
        val serious = level >= RiskLevel.HIGH
        // İzin reddi önerisi yalnızca şüpheli/zararlı durumda; normal uygulamada izinler gizlilik notudur.
        val deny = if (serious) PERMISSION_NAMES.filterKeys { it in ids }.values.toList() else emptyList()
        val steps = mutableListOf<String>()
        val inst = ctx.installed
        val monitoring = if (serious) emptyList() else monitoringCombination(findings, patterns)
        val (headline, summary, isolate) = if (monitoring.isNotEmpty()) Triple(
            // V32: "güvenli" gibi okunmasın; hangi yetkilerin birleştiği ve kanıt bulunmadığı açıkça söylenir. Puan ve seviye
            // değişmez; zararlı belirti olmadığı için internet kesme veya yalıtma önerilmez.
            t("Kötü niyet kanıtı bulunmadı; ama izleme yetkileri bir arada", "No evidence of bad intent; but monitoring powers are combined"),
            t("Bu uygulama şu yetkileri birlikte istiyor: ${monitoring.joinToString()}. Bu birleşim kişisel verilerinizin geniş bir bölümüne erişim verir; casus ve takip yazılımları da aynı birleşimi kullanır. Bu incelemede kötü niyet kanıtı (komuta adresi, banka hedef listesi, gizli kod indirme gibi) bulunmadı; bu, uygulamanın zararsız olduğunu kanıtlamaz. Uygulamanın bu yetkilere neden ihtiyaç duyduğunu biliyorsanız kullanabilirsiniz.",
                "This app asks for these powers together: ${monitoring.joinToString()}. Together they give access to a large part of your personal data; spyware and stalkerware use the same combination. This check found no evidence of bad intent (such as a command address, a list of bank targets or hidden code downloads); that doesn't prove the app is harmless. If you know why the app needs these powers, you can use it."),
            false,
        ) else when (level) {
            RiskLevel.VERY_HIGH -> Triple(
                if (inst) t("Kaldırmanızı öneriyoruz", "We recommend uninstalling it") else t("Kurmanızı önermiyoruz", "We don't recommend installing it"),
                t("Zararlı yazılımlarda görülen güçlü belirtiler var. Kişisel verileriniz veya telefonunuzun kontrolü tehlikeye girebilir.", "It shows strong signs seen in malware. Your personal data or control of your phone could be at risk."),
                !integrity,
            )
            RiskLevel.HIGH -> Triple(
                if (inst) t("Şüpheli: gözden geçirin", "Suspicious: review it") else t("Şüpheli: kurmadan önce iyi düşünün", "Suspicious: think carefully before installing"),
                t("Zararlı yazılımlarda da görülen belirtiler var. Gerçekten ihtiyacınız yoksa kullanmayın; ihtiyacınız varsa koruma seçenekleriyle kısıtlayarak kullanın.", "It shows signs also seen in malware. Don't use it unless you really need it; if you do, restrict it with the protection options."),
                true,
            )
            RiskLevel.MEDIUM -> Triple(
                t("Belirgin bir zararlı belirtisi yok; birkaç noktaya dikkat", "No clear sign of malware; a few points to note"),
                t("Aşağıdaki bulgular normal uygulamalarda da görülebilir. Uygulamayı tanıyorsanız ve kaynağına güveniyorsanız kullanabilirsiniz.", "The findings below can also appear in normal apps. If you know the app and trust its source, you can use it."),
                false,
            )
            RiskLevel.LOW -> Triple(
                t("Zararlı yazılım belirtisi bulunmadı", "No signs of malware found"),
                t("Bu, uygulamanın zararsız olduğunu kanıtlamaz; yalnızca bu incelemede zararlı yazılım belirtisi çıkmadı.", "This doesn't prove the app is harmless; only that this check found no signs of malware."),
                false,
            )
        }
        patterns.forEach { p -> steps += t("Bulunan kalıp: ${p.title}.", "Pattern found: ${p.title}.") }
        if (integrity) steps += t("Dosyayı kurmayın; bozuk veya değiştirilmiş olabilir. Resmi kaynaktan yeniden indirin.", "Don't install the file; it may be damaged or modified. Download it again from the official source.")
        if (serious && !integrity && !ctx.fromStore) {
            steps += if (inst) t("Uygulamayı nereden kurduğunuzu hatırlamıyorsanız veya resmi mağaza dışından kurduysanız kaldırmayı düşünün.", "If you don't remember where you installed it from, or it didn't come from an official store, consider uninstalling it.")
            else t("Uygulamanın resmi mağazada veya geliştiricinin resmi sitesinde olup olmadığını kontrol edin; varsa oradan kurun.", "Check whether the app is in the official store or on the developer's official site; if it is, install it from there.")
        }
        if (isolate) steps += if (inst) t("Kullanmaya devam etmeniz gerekiyorsa raporun altındaki koruma seçenekleriyle internetini, izinlerini ve arka planda çalışmasını kapatın.", "If you need to keep using it, use the protection options under the report to turn off its internet, permissions and background running.")
        else t("Mutlaka kullanmanız gerekiyorsa raporun altındaki koruma seçenekleriyle (internet, izinler, arka plan) kısıtlayarak kurun.", "If you really must use it, install it with the protection options under the report (internet, permissions, background).")
        if ("CODE_REMOTE_INSTALL" in indicatorIds || "PERM_INSTALL_PACKAGES" in indicatorIds) {
            steps += t("Uygulamanın içinden gelen \"güncelleme\" ve \"kur\" isteklerini onaylamayın.", "Don't approve \"update\" or \"install\" requests coming from inside the app.")
        }
        if (deny.isNotEmpty()) steps += if (inst) t("Ayarlar > Uygulamalar'dan şu izinleri kapatın: ${deny.joinToString()}.", "Turn off these permissions in Settings > Apps: ${deny.joinToString()}.")
        else t("Kurarsanız şu izinleri vermeyin: ${deny.joinToString()}.", "If you install it, don't grant these permissions: ${deny.joinToString()}.")
        if (patterns.any { it.id == "PAT_BANKER" }) {
            steps += t("Bu uygulama kuruluyken bankacılık işlemi yapmayın; şüphelenirseniz kaldırın ve bankanızı arayın.", "Don't do any banking while this app is installed; if you're suspicious, uninstall it and call your bank.")
        }
        if (!serious && findings.any { it.informational }) {
            steps += t("Gizlilik notlarındaki izinleri yalnızca kullandığınız özellik gerçekten istediğinde verin.", "Grant the permissions in the privacy notes only when a feature you use really needs them.")
        }
        if (level == RiskLevel.LOW && findings.none { it.informational }) steps += t("İzin isteklerini yine de okuyun; uygulamanın işine yaramayan izinleri vermeyin.", "Still read permission requests; don't grant permissions the app doesn't need.")
        return Verdict(headline, summary, steps.distinct(), deny, isolate)
    }
}
