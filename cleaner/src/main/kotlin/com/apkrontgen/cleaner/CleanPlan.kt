package com.apkrontgen.cleaner

import com.apkrontgen.core.model.ComponentKind
import com.apkrontgen.rules.EvidenceType
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.TrackerListFile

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
    private val CONTROL_BIND_PERMISSIONS = mapOf(
        "android.permission.BIND_ACCESSIBILITY_SERVICE" to "erişilebilirlik hizmeti (ekranı okuyup sizin yerinize dokunabilir)",
        "android.permission.BIND_DEVICE_ADMIN" to "cihaz yöneticisi (kilitleme, silme gibi yetkiler isteyebilir)",
        "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" to "bildirim dinleyici (tüm bildirimlerinizi okuyabilir)",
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
                title = "${shortPerm(perm)} iznini kaldır",
                reason = "Bulgu: $title",
                sideEffect = "Uygulama bu izne dayanan bir özelliği kullanıyorsa o özellik çalışmaz veya uygulama kapanabilir.",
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
                title = "${hit.second}: ${simpleName(c.name)} (${kindLabel(c.kind)}) kapat",
                reason = "Takipçi SDK'sına ait bileşen: ${c.name}",
                sideEffect = if (isProvider) "Sağlayıcılar uygulama açılırken yüklenir; kapatmak açılışta çökmeye yol açabilir."
                else "Takipçinin arka planda veri göndermesi azalır; uygulama koduna gömülü çağrılar sürebilir.",
                // Sağlayıcı kapatmak bazı uygulamaları açılışta çökertebilir: varsayılan kapalı.
                defaultOn = !isProvider,
            )
        }
        val optOut = optOutKeys(detected)
        if (optOut.isNotEmpty()) {
            val names = report.trackers.filter { it.id in OPT_OUT_BY_TRACKER }.joinToString { it.name }
            out += CleanOption(
                id = "optout", kind = CleanOption.Kind.TRACKER_OPT_OUT, target = optOut.joinToString(",") { "${it.first}=${it.second}" },
                title = "Takipçilerin kendi kapatma ayarlarını aç",
                reason = "Kapatma ayarı olan takipçiler: $names",
                sideEffect = "SDK'nın belgelenmiş ayarıdır; kodda bu ayarı yok sayan özel çağrılar varsa etkisiz kalabilir.",
            )
        }

        // 3) Cihaz denetimi veren bileşenler.
        m.components.filter { it.permission in CONTROL_BIND_PERMISSIONS && it.enabled != false }.forEach { c ->
            out += CleanOption(
                id = "comp:${c.name}", kind = CleanOption.Kind.DISABLE_COMPONENT, target = c.name,
                title = "${simpleName(c.name)} bileşenini kapat",
                reason = "Bileşen ${CONTROL_BIND_PERMISSIONS[c.permission]}: ${c.name}",
                sideEffect = "Uygulamanın asıl işi bu yetkiyse (ör. erişilebilirlik aracı) o işlev çalışmaz.",
            )
        }

        // 3b) Diğer uygulamalara korumasız açık bileşenler (başlatıcı ekranı hariç).
        val unprotected = report.findings.firstOrNull { it.ruleId == "EXP_UNPROTECTED" }?.evidence.orEmpty().map { it.value }.toSet()
        m.components.filter { it.name in unprotected && it.enabled != false }.forEach { c ->
            val launcher = c.intentFilters.any { "android.intent.action.MAIN" in it.actions && "android.intent.category.LAUNCHER" in it.categories }
            if (launcher) return@forEach
            out += CleanOption(
                id = "unexport:${c.name}", kind = CleanOption.Kind.UNEXPORT_COMPONENT, target = c.name,
                title = "${simpleName(c.name)} (${kindLabel(c.kind)}) yalnızca uygulamanın kendisine açık olsun",
                reason = "Diğer uygulamalar izin gerekmeden erişebiliyor: ${c.name}",
                sideEffect = "Başka uygulamalardan bu bileşene gelen istekler (ör. paylaşım, bağlantı açma) çalışmaz; sistem duyuruları gelmeye devam eder.",
            )
        }

        // 4) Uygulama bayrakları.
        val app = m.application
        if (app.debuggable == true) out += CleanOption(
            "debuggable", CleanOption.Kind.DEBUGGABLE_OFF, "", "Hata ayıklama modunu kapat",
            "Manifestte android:debuggable=\"true\"",
            "Normal kullanımda etkisi yoktur.",
        )
        if (app.allowBackup != false) out += CleanOption(
            "allowBackup", CleanOption.Kind.ALLOW_BACKUP_OFF, "", "Yedekten veri çıkarılmasını kapat",
            if (app.allowBackup == true) "Manifestte android:allowBackup=\"true\"" else "android:allowBackup belirtilmemiş (varsayılan açık)",
            "Uygulamanın verileri telefon yedeğine girmez.",
        )
        val nsc = facts.networkSecurity
        val cleartext = app.usesCleartextTraffic == true || nsc?.baseCleartextPermitted == true || nsc?.trustsUserCertificates == true
        if (cleartext) {
            val httpCount = facts.code?.urls.orEmpty().count { it.value.startsWith("http://") }
            out += CleanOption(
                "cleartext", CleanOption.Kind.CLEARTEXT_OFF, "", "Şifresiz (http) bağlantıları kapat",
                buildList {
                    if (app.usesCleartextTraffic == true) add("android:usesCleartextTraffic=\"true\"")
                    if (nsc?.baseCleartextPermitted == true) add("ağ güvenliği yapılandırması şifresiz trafiğe izin veriyor")
                    if (nsc?.trustsUserCertificates == true) add("ağ güvenliği yapılandırması kullanıcı sertifikalarına güveniyor")
                }.joinToString("; "),
                if (httpCount > 0) "Kodda $httpCount http:// adresi var; bunlara bağlanan özellikler (ör. yayın akışı) çalışmayabilir."
                else "Uygulama şifresiz adreslere bağlanıyorsa o bağlantılar kurulamaz.",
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
            val where = f.evidence.mapNotNull { e -> e.detail?.takeIf { it.startsWith("çağıran") }?.let { "${e.value} ($it)" } }.take(3)
            out += CleanOption(
                id = "dex:${cat.name}", kind = CleanOption.Kind.DEX_NEUTRALIZE,
                target = cat.name + if (extra.isEmpty()) "" else "|" + extra.joinToString(","),
                title = "${cat.label} kodunu etkisizleştir (derin)",
                reason = "Bulgu: ${f.title}" + if (where.isEmpty()) "" else ". Kanıt: " + where.joinToString("; "),
                sideEffect = sideEffect,
            )
        }
        add(DexCategory.EXEC, listOf("CODE_EXEC", "CODE_ROOT_SEARCH"), "Komut çalıştırmaya çalışan özellik hata alır; uygulama bu hatayı karşılamıyorsa kapanabilir.")
        add(DexCategory.DEX_LOAD, listOf("CODE_DYNAMIC_LOADING"), "Sonradan yüklenen eklentiler hiç yüklenmez; bunlara dayanan özellikler çalışmaz veya uygulama açılmaz.")
        add(DexCategory.SMS, listOf("CODE_SMS_SEND"), "Uygulama SMS gönderdiğini sanır ama hiçbir SMS gitmez.")
        add(DexCategory.JS_BRIDGE, listOf("WEB_JS_BRIDGE"), "Web sayfası uygulamanın içine erişemez; arayüzü web sayfası olan uygulamalarda (ör. yayın listesi, oynatıcı) bazı düğmeler çalışmayabilir, reklamlar da bozulabilir.")
        val installMethods = byRule["CODE_REMOTE_INSTALL"]?.evidence.orEmpty()
            .map { it.value }
            .filter { it in report.facts.code?.appMethods.orEmpty() && it.substringAfterLast('.').contains("install", ignoreCase = true) }
            .toSet()
        if (disablesComponents) out += CleanOption(
            id = "dex:${DexCategory.COMPONENT_TOGGLE.name}", kind = CleanOption.Kind.DEX_NEUTRALIZE, target = DexCategory.COMPONENT_TOGGLE.name,
            title = "Kapatılan bileşenlerin yeniden açılmasını engelle (derin)",
            reason = "Kapatılan bileşenleri uygulama kendi kodundan yeniden açabilir; bu çağrı etkisizleştirilir.",
            sideEffect = "Uygulamanın simge değiştirme gibi kendi bileşenlerini açıp kapatan özellikleri çalışmaz.",
        )
        add(DexCategory.INSTALL, listOf("CODE_REMOTE_INSTALL"), "Uygulama içinden gelen \"güncelleme kur\" adımı hiçbir şey yapmaz; güncellemeyi siz elle, inceleyerek yaparsınız.", installMethods)
        return out
    }

    private fun shortPerm(p: String) = p.substringAfterLast('.')
    private fun simpleName(c: String) = c.substringAfterLast('.')
    private fun kindLabel(k: ComponentKind) = when (k) {
        ComponentKind.SERVICE -> "hizmet"
        ComponentKind.RECEIVER -> "alıcı"
        ComponentKind.PROVIDER -> "sağlayıcı"
        else -> "ekran"
    }
}
