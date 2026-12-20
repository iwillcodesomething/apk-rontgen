package com.apkrontgen.app.isolation

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import android.os.UserManager
import com.apkrontgen.rules.EvidenceType
import com.apkrontgen.rules.Report
import com.apkrontgen.core.i18n.t

/**
 * Katman 1 (V7) — sıfır değişiklikli koruma: APK'ye dokunmadan, yalıtılmış alanın yöneticisi olarak
 * seçilen izinleri o uygulama için kalıcı olarak reddeder (DevicePolicyManager.setPermissionGrantState).
 *
 * Sınırlar (kullanıcıya da gösterilir):
 *  - Yalnızca "çalışma anında sorulan" (tehlikeli) izinler engellenebilir. Reklam kimliği (AD_ID),
 *    internet gibi normal izinler bu yolla engellenemez.
 *  - "Bilinmeyen uygulama kurma" ayrı bir yetkidir; alan genelinde [setInstallBlocked] ile kapatılır.
 */
object PermissionPolicy {
    const val EXTRA_PACKAGE = "com.apkrontgen.app.extra.PAKET"
    const val EXTRA_DENY = "com.apkrontgen.app.extra.ENGELLENECEK_IZINLER"

    private const val PREFS = "izin_politikasi"
    private const val KEY_INSTALL_BLOCK = "_kurulum_engeli"

    /** Android'in çalışma anı izinleri (profil sahibi bunları reddedebilir). */
    private val RUNTIME = setOf(
        "android.permission.READ_SMS", "android.permission.RECEIVE_SMS", "android.permission.SEND_SMS",
        "android.permission.RECEIVE_MMS", "android.permission.RECEIVE_WAP_PUSH",
        "android.permission.READ_CALL_LOG", "android.permission.WRITE_CALL_LOG", "android.permission.PROCESS_OUTGOING_CALLS",
        "android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS", "android.permission.GET_ACCOUNTS",
        "android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION", "android.permission.ACCESS_BACKGROUND_LOCATION",
        "android.permission.RECORD_AUDIO", "android.permission.CAMERA",
        "android.permission.READ_PHONE_STATE", "android.permission.READ_PHONE_NUMBERS", "android.permission.CALL_PHONE",
        "android.permission.BODY_SENSORS", "android.permission.BODY_SENSORS_BACKGROUND", "android.permission.ACTIVITY_RECOGNITION",
        "android.permission.READ_EXTERNAL_STORAGE", "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO",
        "android.permission.READ_CALENDAR", "android.permission.WRITE_CALENDAR",
        "android.permission.BLUETOOTH_SCAN", "android.permission.NEARBY_WIFI_DEVICES",
    )

    /** Bulgularda kanıt olarak geçen ve bu yolla engellenebilen izinler (izin → bulgu başlığı). */
    fun suggestions(report: Report): Map<String, String> {
        val declared = report.facts.manifest.usesPermissions.map { it.name }.toSet()
        val out = LinkedHashMap<String, String>()
        report.findings.forEach { f ->
            f.evidence.filter { it.type == EvidenceType.PERMISSION && it.value in declared && it.value in RUNTIME }
                .forEach { out.putIfAbsent(it.value, f.title) }
        }
        return out
    }

    /** Bulgularda geçen ama bu yolla engellenemeyen izinler (kullanıcıya açıkça söylenir). */
    fun notBlockable(report: Report): List<String> {
        val declared = report.facts.manifest.usesPermissions.map { it.name }.toSet()
        return report.findings.flatMap { f -> f.evidence.filter { it.type == EvidenceType.PERMISSION && it.value in declared }.map { it.value } }
            .filter { it !in RUNTIME }.distinct()
    }

    // ---- Profil içinde: bekleyen ve uygulanan kurallar ----

    fun savePending(ctx: Context, pkg: String, perms: Collection<String>) {
        prefs(ctx).edit().putStringSet(pkg, perms.toSet()).apply()
    }

    fun rulesFor(ctx: Context, pkg: String): Set<String> = prefs(ctx).getStringSet(pkg, emptySet()).orEmpty()

    /** Kayıtlı kuralları kurulu uygulamalara uygular. Uygulanan izin sayısını döndürür. */
    fun applyAll(ctx: Context): Int {
        if (!Isolation.isInsideIsolatedProfile(ctx)) return 0
        var n = 0
        prefs(ctx).all.forEach { (pkg, v) ->
            if (pkg.startsWith("_") || v !is Set<*>) return@forEach
            if (!isInstalled(ctx, pkg)) return@forEach
            v.filterIsInstance<String>().forEach { if (setDenied(ctx, pkg, it, true)) n++ }
        }
        return n
    }

    fun setDenied(ctx: Context, pkg: String, perm: String, denied: Boolean): Boolean = runCatching {
        dpm(ctx).setPermissionGrantState(
            Isolation.adminComponent(ctx), pkg, perm,
            if (denied) DevicePolicyManager.PERMISSION_GRANT_STATE_DENIED else DevicePolicyManager.PERMISSION_GRANT_STATE_DEFAULT,
        )
    }.getOrDefault(false)

    fun isDenied(ctx: Context, pkg: String, perm: String): Boolean = runCatching {
        dpm(ctx).getPermissionGrantState(Isolation.adminComponent(ctx), pkg, perm) == DevicePolicyManager.PERMISSION_GRANT_STATE_DENIED
    }.getOrDefault(false)

    /** Kullanıcı açıp kapatınca kalıcı kuralı da günceller. */
    fun toggle(ctx: Context, pkg: String, perm: String, denied: Boolean): Boolean {
        val ok = setDenied(ctx, pkg, perm, denied)
        if (ok) {
            val now = rulesFor(ctx, pkg).toMutableSet().apply { if (denied) add(perm) else remove(perm) }
            savePending(ctx, pkg, now)
        }
        return ok
    }

    /** Uygulamanın istediği, engellenebilen (tehlikeli) izinler. */
    fun requestedRuntimePermissions(ctx: Context, pkg: String): List<String> {
        val pm = ctx.packageManager
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            else @Suppress("DEPRECATION") pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
        }.getOrNull() ?: return emptyList()
        return info.requestedPermissions.orEmpty().filter { p ->
            p in RUNTIME || runCatching {
                val pi = pm.getPermissionInfo(p, 0)
                val base = if (Build.VERSION.SDK_INT >= 28) pi.protection else @Suppress("DEPRECATION") (pi.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE)
                base == PermissionInfo.PROTECTION_DANGEROUS
            }.getOrDefault(false)
        }.distinct()
    }

    // ---- Alan geneli ayarlar ----

    /** Yalıtılmış alandaki uygulamaların başka APK kurmasını (bilinmeyen kaynaklar) engeller. */
    fun setInstallBlocked(ctx: Context, blocked: Boolean, remember: Boolean = true): Boolean = runCatching {
        val dpm = dpm(ctx)
        val admin = Isolation.adminComponent(ctx)
        if (blocked) dpm.addUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        else dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        if (remember) prefs(ctx).edit().putBoolean(KEY_INSTALL_BLOCK, blocked).apply()
        true
    }.getOrDefault(false)

    /** Kullanıcının tercihi; hiç seçilmediyse GitHub sürümünde varsayılan açık. */
    fun installBlockWanted(ctx: Context, defaultOn: Boolean): Boolean = prefs(ctx).getBoolean(KEY_INSTALL_BLOCK, defaultOn)

    fun isInstallBlocked(ctx: Context): Boolean = runCatching {
        dpm(ctx).getUserRestrictions(Isolation.adminComponent(ctx)).getBoolean(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
    }.getOrDefault(false)

    /** Alandaki tüm uygulamaların yeni izin isteklerini otomatik reddet (aç/kapat). */
    fun setAutoDeny(ctx: Context, on: Boolean): Boolean = runCatching {
        dpm(ctx).setPermissionPolicy(
            Isolation.adminComponent(ctx),
            if (on) DevicePolicyManager.PERMISSION_POLICY_AUTO_DENY else DevicePolicyManager.PERMISSION_POLICY_PROMPT,
        )
        true
    }.getOrDefault(false)

    fun isAutoDeny(ctx: Context): Boolean = runCatching {
        dpm(ctx).getPermissionPolicy(Isolation.adminComponent(ctx)) == DevicePolicyManager.PERMISSION_POLICY_AUTO_DENY
    }.getOrDefault(false)

    fun label(perm: String): String = LABELS[perm] ?: perm.substringAfterLast('.')

    private val LABELS get() = mapOf(
        "android.permission.READ_SMS" to t("SMS okuma", "Read SMS"), "android.permission.RECEIVE_SMS" to t("SMS alma", "Receive SMS"), "android.permission.SEND_SMS" to t("SMS gönderme", "Send SMS"),
        "android.permission.READ_CALL_LOG" to t("Arama kaydı okuma", "Read call log"), "android.permission.WRITE_CALL_LOG" to t("Arama kaydı yazma", "Write call log"),
        "android.permission.READ_CONTACTS" to t("Rehber okuma", "Read contacts"), "android.permission.WRITE_CONTACTS" to t("Rehber yazma", "Write contacts"),
        "android.permission.GET_ACCOUNTS" to t("Hesap listesi", "Account list"),
        "android.permission.ACCESS_FINE_LOCATION" to t("Kesin konum", "Precise location"), "android.permission.ACCESS_COARSE_LOCATION" to t("Yaklaşık konum", "Approximate location"),
        "android.permission.ACCESS_BACKGROUND_LOCATION" to t("Arka planda konum", "Background location"),
        "android.permission.RECORD_AUDIO" to t("Mikrofon", "Microphone"), "android.permission.CAMERA" to t("Kamera", "Camera"),
        "android.permission.READ_PHONE_STATE" to t("Telefon durumu ve kimlikleri", "Phone status and IDs"), "android.permission.CALL_PHONE" to t("Arama yapma", "Make calls"),
        "android.permission.READ_EXTERNAL_STORAGE" to t("Depolama okuma", "Read storage"), "android.permission.WRITE_EXTERNAL_STORAGE" to t("Depolama yazma", "Write storage"),
        "android.permission.BODY_SENSORS" to t("Vücut sensörleri", "Body sensors"), "android.permission.ACTIVITY_RECOGNITION" to t("Fiziksel etkinlik", "Physical activity"),
        "android.permission.READ_CALENDAR" to t("Takvim okuma", "Read calendar"), "android.permission.WRITE_CALENDAR" to t("Takvim yazma", "Write calendar"),
    )

    private fun isInstalled(ctx: Context, pkg: String) = runCatching { ctx.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun dpm(ctx: Context) = ctx.getSystemService(DevicePolicyManager::class.java)
}
