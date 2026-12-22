package com.apkrontgen.cleaner

import com.apkrontgen.core.model.ComponentKind
import com.apkrontgen.rules.EvidenceType
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.TrackerListFile
import com.apkrontgen.core.i18n.t

/** Temizlenmiş kopyada yapılabilecek tek bir değişiklik. Kullanıcı tek tek açıp kapatabilir. */
data class CleanOption(
    val id: String,
    val kind: Kind,
    /** İzin adı, bileşen sınıfı veya meta-data adı; bayraklar için boş. */
    val target: String,
    /** Kullanıcıya gösterilen kısa ad. */
    val title: String,
    /** Neden önerildiği (bulguya dayalı kanıt). */
    val reason: String,
    /** Neyi bozabileceği. */
    val sideEffect: String,
    val defaultOn: Boolean = true,
) {
    enum class Kind { REMOVE_PERMISSION, DISABLE_COMPONENT, DEBUGGABLE_OFF, ALLOW_BACKUP_OFF, CLEARTEXT_OFF, TRACKER_OPT_OUT, DEX_NEUTRALIZE, UNEXPORT_COMPONENT }

    /** Derin temizlik seçeneği: hangi davranış ve (uzaktan kurma için) etkisizleştirilecek uygulama metotları. */
    val dexCategory: DexCategory? get() = if (kind == Kind.DEX_NEUTRALIZE) DexCategory.valueOf(target.substringBefore('|')) else null
    val dexAppMethods: Set<String> get() = if (kind == Kind.DEX_NEUTRALIZE) target.substringAfter('|', "").split(',').filter { it.isNotBlank() }.toSet() else emptySet()
}

/**
 * Rapordaki bulgulardan temizleme seçenekleri üretir.
 *
 * Sınır (değişmez): yalnızca manifest ve bileşen düzeyi. Kod (DEX) yamalama, gizleme,
 * imza denetimi atlatma, lisans/ödeme koruması kaldırma yoktur ve eklenmez.
 */
object CleanPlanner {
    /** Kaldırılınca uygulamanın temel işlevini neredeyse kesin bozacak izinler önerilmez. */
    private val NEVER_REMOVE = setOf(
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
        "android.permission.WAKE_LOCK",
        "android.permission.FOREGROUND_SERVICE",
    )

    /** Kötüye kullanılınca cihazın denetimini veren bileşen türleri (bağlama izni). */
    private val CONTROL_BIND_PERMISSIONS: Map<String, String>
        get() = mapOf(
            "android.permission.BIND_ACCESSIBILITY_SERVICE" to t("erişilebilirlik hizmeti (ekranı okuyup sizin yerinize dokunabilir)",
                "an accessibility service (can read the screen and tap for you)"),
            "android.permission.BIND_DEVICE_ADMIN" to t("cihaz yöneticisi (kilitleme, silme gibi yetkiler isteyebilir)",
                "a device admin (can ask for powers like locking or wiping)"),
            "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" to t("bildirim dinleyici (tüm bildirimlerinizi okuyabilir)",
                "a notification listener (can read all your notifications)"),
        )

    /** Takipçi SDK'larının desteklediği, belgelenmiş kapatma anahtarları (manifest meta-data), takipçi kimliğine göre. */
    private val OPT_OUT_BY_TRACKER: Map<String, List<Pair<String, Boolean>>> = mapOf(
        "firebase_analytics" to listOf("firebase_analytics_collection_deactivated" to true, "google_analytics_adid_collection_enabled" to false),
        "google_analytics" to listOf("firebase_analytics_collection_deactivated" to true, "google_analytics_adid_collection_enabled" to false),
        "crashlytics" to listOf("firebase_crashlytics_collection_enabled" to false),
        "facebook_analytics" to listOf("com.facebook.sdk.AutoLogAppEventsEnabled" to false, "com.facebook.sdk.AdvertiserIDCollectionEnabled" to false),
        "facebook_ads" to listOf("com.facebook.sdk.AutoLogAppEventsEnabled" to false, "com.facebook.sdk.AdvertiserIDCollectionEnabled" to false),
    )

    /** Bulunan takipçiler için uygulanacak kapatma anahtarları ("anahtar=değer"). */
    fun optOutKeys(trackerIds: Collection<String>): List<Pair<String, Boolean>> =
        trackerIds.flatMap { OPT_OUT_BY_TRACKER[it].orEmpty() }.distinctBy { it.first }

    fun plan(report: Report, trackerList: TrackerListFile?): List<CleanOption> {
        val facts = report.facts
        val m = facts.manifest
        val declared = m.usesPermissions.map { it.name }.toSet()
        val out = mutableListOf<CleanOption>()

        // 1) Bulgularda kanıt olarak geçen izinler.
        val permReasons = LinkedHashMap<String, String>()
        report.findings.forEach { f ->
            f.evidence.filter { it.type == EvidenceType.PERMISSION && it.value in declared && it.value !in NEVER_REMOVE }
                .forEach { e -> permReasons.putIfAbsent(e.value, f.title) }
        }
        permReasons.forEach { (perm, title) ->
            out += CleanOption(
                id = "perm:$perm", kind = CleanOption.Kind.REMOVE_PERMISSION, target = perm,
                title = t("${shortPerm(perm)} iznini kaldır", "Remove the ${shortPerm(perm)} permission"),
                reason = t("Bulgu: $title", "Finding: $title"),
                sideEffect = t("Uygulama bu izne dayanan bir özelliği kullanıyorsa o özellik çalışmaz veya uygulama kapanabilir.", "If the app uses a feature that relies on this permission, that feature won't work or the app may close."),
            )
        }

        // 2) Takipçi SDK'larının arka plan bileşenleri.
        val detected = report.trackers.map { it.id }.toSet()
        val prefixes = trackerList?.trackers.orEmpty().filter { it.id in detected }
            .flatMap { t -> t.packages.map { it.trimEnd('.') to t.name } }
        m.components.forEach { c ->
            val hit = prefixes.firstOrNull { (p, _) -> c.name == p || c.name.startsWith("$p.") } ?: return@forEach
            if (c.kind == ComponentKind.ACTIVITY || c.kind == ComponentKind.ACTIVITY_ALIAS) return@forEach
            if (c.enabled == false) return@forEach
            val isProvider = c.kind == ComponentKind.PROVIDER
            out += CleanOption(
                id = "comp:${c.name}", kind = CleanOption.Kind.DISABLE_COMPONENT, target = c.name,
                title = t("${hit.second}: ${simpleName(c.name)} (${kindLabel(c.kind)}) kapat", "${hit.second}: disable ${simpleName(c.name)} (${kindLabel(c.kind)})"),
                reason = t("Takipçi SDK'sına ait bileşen: ${c.name}", "Component belonging to a tracker SDK: ${c.name}"),
                sideEffect = if (isProvider) t("Sağlayıcılar uygulama açılırken yüklenir; kapatmak açılışta çökmeye yol açabilir.", "Providers load when the app starts; disabling one may make the app crash on start.")
                else t("Takipçinin arka planda veri göndermesi azalır; uygulama koduna gömülü çağrılar sürebilir.", "The tracker sends less data in the background; calls built into the app's code may continue."),
                // Sağlayıcı kapatmak bazı uygulamaları açılışta çökertebilir: varsayılan kapalı.
                defaultOn = !isProvider,
            )
        }
        val optOut = optOutKeys(detected)
        if (optOut.isNotEmpty()) {
            val names = report.trackers.filter { it.id in OPT_OUT_BY_TRACKER }.joinToString { it.name }
            out += CleanOption(
                id = "optout", kind = CleanOption.Kind.TRACKER_OPT_OUT, target = optOut.joinToString(",") { "${it.first}=${it.second}" },
                title = t("Takipçilerin kendi kapatma ayarlarını aç", "Turn on the trackers' own opt-out settings"),
                reason = t("Kapatma ayarı olan takipçiler: $names", "Trackers with an opt-out setting: $names"),
                sideEffect = t("SDK'nın belgelenmiş ayarıdır; kodda bu ayarı yok sayan özel çağrılar varsa etkisiz kalabilir.", "This is the SDK's documented setting; it may have no effect if the code has custom calls that ignore it."),
            )
        }

        // 3) Cihaz denetimi veren bileşenler.
        m.components.filter { it.permission in CONTROL_BIND_PERMISSIONS && it.enabled != false }.forEach { c ->
            out += CleanOption(
                id = "comp:${c.name}", kind = CleanOption.Kind.DISABLE_COMPONENT, target = c.name,
                title = t("${simpleName(c.name)} bileşenini kapat", "Disable the ${simpleName(c.name)} component"),
                reason = t("Bileşen ${CONTROL_BIND_PERMISSIONS[c.permission]}: ${c.name}", "The component is ${CONTROL_BIND_PERMISSIONS[c.permission]}: ${c.name}"),
                sideEffect = t("Uygulamanın asıl işi bu yetkiyse (ör. erişilebilirlik aracı) o işlev çalışmaz.", "If this power is the app's main purpose (e.g. an accessibility tool), that function won't work."),
            )
        }

        // 3b) Diğer uygulamalara korumasız açık bileşenler (başlatıcı ekranı hariç).
        val unprotected = report.findings.firstOrNull { it.ruleId == "EXP_UNPROTECTED" }?.evidence.orEmpty().map { it.value }.toSet()
        m.components.filter { it.name in unprotected && it.enabled != false }.forEach { c ->
            val launcher = c.intentFilters.any { "android.intent.action.MAIN" in it.actions && "android.intent.category.LAUNCHER" in it.categories }
            if (launcher) return@forEach
            out += CleanOption(
                id = "unexport:${c.name}", kind = CleanOption.Kind.UNEXPORT_COMPONENT, target = c.name,
                title = t("${simpleName(c.name)} (${kindLabel(c.kind)}) yalnızca uygulamanın kendisine açık olsun", "Make ${simpleName(c.name)} (${kindLabel(c.kind)}) open only to the app itself"),
                reason = t("Diğer uygulamalar izin gerekmeden erişebiliyor: ${c.name}", "Other apps can access it without a permission: ${c.name}"),
                sideEffect = t("Başka uygulamalardan bu bileşene gelen istekler (ör. paylaşım, bağlantı açma) çalışmaz; sistem duyuruları gelmeye devam eder.", "Requests from other apps to this component (e.g. sharing, opening links) won't work; system broadcasts still arrive."),
            )
        }

        // 4) Uygulama bayrakları.
        val app = m.application
        if (app.debuggable == true) out += CleanOption(
            "debuggable", CleanOption.Kind.DEBUGGABLE_OFF, "", t("Hata ayıklama modunu kapat", "Turn off debug mode"),
            t("Manifestte android:debuggable=\"true\"", "The manifest has android:debuggable=\"true\""),
            t("Normal kullanımda etkisi yoktur.", "No effect in normal use."),
        )
        if (app.allowBackup != false) out += CleanOption(
            "allowBackup", CleanOption.Kind.ALLOW_BACKUP_OFF, "", t("Yedekten veri çıkarılmasını kapat", "Turn off data extraction via backup"),
            if (app.allowBackup == true) t("Manifestte android:allowBackup=\"true\"", "The manifest has android:allowBackup=\"true\"") else t("android:allowBackup belirtilmemiş (varsayılan açık)", "android:allowBackup not set (on by default)"),
            t("Uygulamanın verileri telefon yedeğine girmez.", "The app's data won't go into phone backups."),
        )
        val nsc = facts.networkSecurity
        val cleartext = app.usesCleartextTraffic == true || nsc?.baseCleartextPermitted == true || nsc?.trustsUserCertificates == true
        if (cleartext) {
            val httpCount = facts.code?.urls.orEmpty().count { it.value.startsWith("http://") }
            out += CleanOption(
                "cleartext", CleanOption.Kind.CLEARTEXT_OFF, "", t("Şifresiz (http) bağlantıları kapat", "Turn off unencrypted (http) connections"),
                buildList {
                    if (app.usesCleartextTraffic == true) add("android:usesCleartextTraffic=\"true\"")
                    if (nsc?.baseCleartextPermitted == true) add(t("ağ güvenliği yapılandırması şifresiz trafiğe izin veriyor", "the network security config allows unencrypted traffic"))
                    if (nsc?.trustsUserCertificates == true) add(t("ağ güvenliği yapılandırması kullanıcı sertifikalarına güveniyor", "the network security config trusts user certificates"))
                }.joinToString("; "),
                if (httpCount > 0) t("Kodda $httpCount http:// adresi var; bunlara bağlanan özellikler (ör. yayın akışı) çalışmayabilir.", "The code has $httpCount http:// addresses; features that connect to them (e.g. streams) may not work.")
                else t("Uygulama şifresiz adreslere bağlanıyorsa o bağlantılar kurulamaz.", "If the app connects to unencrypted addresses, those connections will fail."),
            )
        }
        out += deepOptions(report, out.any { it.kind == CleanOption.Kind.DISABLE_COMPONENT && it.defaultOn })
        return out.distinctBy { it.id }
    }

    /** Derin temizlik (DEX): yalnızca bulgularla kanıtlanmış davranışlar için önerilir. */
    private fun deepOptions(report: Report, disablesComponents: Boolean): List<CleanOption> {
        val byRule = report.findings.associateBy { it.ruleId }
        val out = mutableListOf<CleanOption>()
        fun add(cat: DexCategory, ruleIds: List<String>, sideEffect: String, extra: Set<String> = emptySet()) {
            val f = ruleIds.firstNotNullOfOrNull { byRule[it] } ?: return
            val where = f.evidence.mapNotNull { e -> e.detail?.takeIf { it.startsWith("çağıran") || it.startsWith("called by") }?.let { "${e.value} ($it)" } }.take(3)
            out += CleanOption(
                id = "dex:${cat.name}", kind = CleanOption.Kind.DEX_NEUTRALIZE,
                target = cat.name + if (extra.isEmpty()) "" else "|" + extra.joinToString(","),
                title = t("${cat.label} kodunu etkisizleştir (derin)", "Neutralize ${cat.label} code (deep)"),
                reason = t("Bulgu: ${f.title}", "Finding: ${f.title}") + if (where.isEmpty()) "" else t(". Kanıt: ", ". Evidence: ") + where.joinToString("; "),
                sideEffect = sideEffect,
            )
        }
        add(DexCategory.EXEC, listOf("CODE_EXEC", "CODE_ROOT_SEARCH"), t("Komut çalıştırmaya çalışan özellik hata alır; uygulama bu hatayı karşılamıyorsa kapanabilir.", "A feature that tries to run commands gets an error; the app may close if it doesn't handle that error."))
        add(DexCategory.DEX_LOAD, listOf("CODE_DYNAMIC_LOADING"), t("Sonradan yüklenen eklentiler hiç yüklenmez; bunlara dayanan özellikler çalışmaz veya uygulama açılmaz.", "Plugins loaded later won't load at all; features that rely on them won't work or the app won't open."))
        add(DexCategory.SMS, listOf("CODE_SMS_SEND"), t("Uygulama SMS gönderdiğini sanır ama hiçbir SMS gitmez.", "The app thinks it sent an SMS, but no SMS is sent."))
        add(DexCategory.JS_BRIDGE, listOf("WEB_JS_BRIDGE"), t("Web sayfası uygulamanın içine erişemez; arayüzü web sayfası olan uygulamalarda (ör. yayın listesi, oynatıcı) bazı düğmeler çalışmayabilir, reklamlar da bozulabilir.", "Web pages can't reach into the app; in apps whose interface is a web page (e.g. channel list, player) some buttons may not work and ads may break."))
        val installMethods = byRule["CODE_REMOTE_INSTALL"]?.evidence.orEmpty()
            .map { it.value }
            .filter { it in report.facts.code?.appMethods.orEmpty() && it.substringAfterLast('.').contains("install", ignoreCase = true) }
            .toSet()
        if (disablesComponents) out += CleanOption(
            id = "dex:${DexCategory.COMPONENT_TOGGLE.name}", kind = CleanOption.Kind.DEX_NEUTRALIZE, target = DexCategory.COMPONENT_TOGGLE.name,
            title = t("Kapatılan bileşenlerin yeniden açılmasını engelle (derin)", "Block re-enabling of disabled components (deep)"),
            reason = t("Kapatılan bileşenleri uygulama kendi kodundan yeniden açabilir; bu çağrı etkisizleştirilir.", "The app can re-enable disabled components from its own code; this call is neutralized."),
            sideEffect = t("Uygulamanın simge değiştirme gibi kendi bileşenlerini açıp kapatan özellikleri çalışmaz.", "App features that turn its own components on or off, like changing the icon, won't work."),
        )
        add(DexCategory.INSTALL, listOf("CODE_REMOTE_INSTALL"), t("Uygulama içinden gelen \"güncelleme kur\" adımı hiçbir şey yapmaz; güncellemeyi siz elle, inceleyerek yaparsınız.", "The \"install update\" step from inside the app does nothing; you update manually after checking."), installMethods)
        return out
    }

    private fun shortPerm(p: String) = p.substringAfterLast('.')
    private fun simpleName(c: String) = c.substringAfterLast('.')
    private fun kindLabel(k: ComponentKind) = when (k) {
        ComponentKind.SERVICE -> t("hizmet", "service")
        ComponentKind.RECEIVER -> t("alıcı", "receiver")
        ComponentKind.PROVIDER -> t("sağlayıcı", "provider")
        else -> t("ekran", "screen")
    }
}
