package com.apkrontgen.app.guard

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import com.apkrontgen.app.isolation.NetBlock
import com.apkrontgen.core.i18n.t
import org.json.JSONObject

/**
 * V13: ikinci profil olmadan, şüpheli bir uygulamayı ana telefonda dizginleme (Ekrem: "iş profili verimsiz").
 *
 * Katmanlar (her biri ayrı açılıp kapatılır, hepsi geri alınabilir):
 *  - İnternet: Shizuku hazırsa Android'in kendi güvenlik duvarı (cmd connectivity, chain3); değilse yerel VPN.
 *  - İzinler: tehlikeli izinler geri alınır ve "kullanıcı reddetti" olarak sabitlenir; ilgili AppOps "yok say".
 *  - Arka plan: arka planda çalışma (RUN_IN_BACKGROUND / RUN_ANY_IN_BACKGROUND) kapatılır, bekleme grubu "kısıtlı".
 *  - Askıya alma: uygulama siz açana kadar çalışamaz, bildirim gösteremez (pm suspend).
 * Android, internet kuralını telefon yeniden başlayınca siler; APK Röntgen açıldığında Shizuku hazırsa yeniden uygular.
 */
object Koruma {
    data class Ayar(val internet: Boolean = true, val izinler: Boolean = true, val arkaPlan: Boolean = true, val askida: Boolean = false) {
        fun json() = JSONObject().put("i", internet).put("p", izinler).put("b", arkaPlan).put("s", askida).toString()
        companion object {
            fun of(s: String?) = s?.let { runCatching { JSONObject(it) }.getOrNull() }?.let {
                Ayar(it.optBoolean("i", true), it.optBoolean("p", true), it.optBoolean("b", true), it.optBoolean("s", false))
            }
        }
    }

    /** Tehlikeli izin → ilgili AppOps adları (izin geri alınsa da AppOps ile ikinci kilit). */
    private val IZINLER: Map<String, List<String>> = linkedMapOf(
        "android.permission.CAMERA" to listOf("CAMERA"),
        "android.permission.RECORD_AUDIO" to listOf("RECORD_AUDIO"),
        "android.permission.ACCESS_FINE_LOCATION" to listOf("FINE_LOCATION"),
        "android.permission.ACCESS_COARSE_LOCATION" to listOf("COARSE_LOCATION"),
        "android.permission.ACCESS_BACKGROUND_LOCATION" to emptyList(),
        "android.permission.READ_CONTACTS" to listOf("READ_CONTACTS"),
        "android.permission.WRITE_CONTACTS" to listOf("WRITE_CONTACTS"),
        "android.permission.GET_ACCOUNTS" to emptyList(),
        "android.permission.READ_CALL_LOG" to listOf("READ_CALL_LOG"),
        "android.permission.WRITE_CALL_LOG" to listOf("WRITE_CALL_LOG"),
        "android.permission.READ_SMS" to listOf("READ_SMS"),
        "android.permission.RECEIVE_SMS" to listOf("RECEIVE_SMS"),
        "android.permission.SEND_SMS" to listOf("SEND_SMS"),
        "android.permission.READ_PHONE_STATE" to listOf("READ_PHONE_STATE"),
        "android.permission.READ_PHONE_NUMBERS" to emptyList(),
        "android.permission.CALL_PHONE" to listOf("CALL_PHONE"),
        "android.permission.BODY_SENSORS" to listOf("BODY_SENSORS"),
        "android.permission.ACTIVITY_RECOGNITION" to listOf("ACTIVITY_RECOGNITION"),
        "android.permission.READ_EXTERNAL_STORAGE" to listOf("READ_EXTERNAL_STORAGE"),
        "android.permission.WRITE_EXTERNAL_STORAGE" to listOf("WRITE_EXTERNAL_STORAGE"),
        "android.permission.READ_MEDIA_IMAGES" to listOf("READ_MEDIA_IMAGES"),
        "android.permission.READ_MEDIA_VIDEO" to listOf("READ_MEDIA_VIDEO"),
        "android.permission.READ_MEDIA_AUDIO" to listOf("READ_MEDIA_AUDIO"),
        "android.permission.BLUETOOTH_SCAN" to emptyList(),
        "android.permission.NEARBY_WIFI_DEVICES" to emptyList(),
    )
    /** İzinden bağımsız AppOps kilitleri: pano okuma, üstte pencere, uygulama kurdurma, kullanım erişimi. */
    private val EK_APPOPS = listOf("READ_CLIPBOARD", "SYSTEM_ALERT_WINDOW", "REQUEST_INSTALL_PACKAGES", "GET_USAGE_STATS")
    private val ARKA_PLAN_APPOPS = listOf("RUN_IN_BACKGROUND", "RUN_ANY_IN_BACKGROUND")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("koruma", Context.MODE_PRIVATE)

    fun korunanlar(ctx: Context): Map<String, Ayar> =
        prefs(ctx).all.mapNotNull { (k, v) -> if (k.startsWith("pkg:")) Ayar.of(v as? String)?.let { k.removePrefix("pkg:") to it } else null }.toMap()

    fun ayar(ctx: Context, pkg: String): Ayar? = Ayar.of(prefs(ctx).getString("pkg:$pkg", null))

    /** "Kur ve koru": kurulum bitince uygulanacak ayar. */
    fun bekleyen(ctx: Context, pkg: String, a: Ayar = Ayar()) { prefs(ctx).edit().putString("bekle:$pkg", a.json()).apply() }

    fun kurulu(ctx: Context, pkg: String) = runCatching { ctx.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

    private fun info(ctx: Context, pkg: String): PackageInfo? = runCatching {
        ctx.packageManager.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
    }.getOrNull()

    /** Uygulamanın istediği ve kilitlenebilen tehlikeli izinler. */
    fun kilitlenebilirIzinler(ctx: Context, pkg: String): List<String> {
        val req = info(ctx, pkg)?.requestedPermissions.orEmpty().toSet()
        return IZINLER.keys.filter { it in req }
    }

    data class Rapor(val uygulanan: List<String>, val hatalar: List<String>, val vpnOnayi: Intent? = null)

    /**
     * Ayarı uygular (ve kaydeder). Kapatılan katmanlar geri alınır. Shizuku yoksa yalnızca internet (VPN) uygulanır.
     */
    suspend fun uygula(ctx: Context, pkg: String, a: Ayar): Rapor {
        val eski = ayar(ctx, pkg)
        prefs(ctx).edit().putString("pkg:$pkg", a.json()).remove("bekle:$pkg").apply()
        val ok = mutableListOf<String>(); val err = mutableListOf<String>()
        val shizuku = Kabuk.durum(ctx) == Kabuk.Durum.HAZIR
        suspend fun sh(vararg c: String): Boolean {
            val r = Kabuk.calistir(*c)
            if (!r.basarili) err += c.joinToString(" ") + ": " + r.cikti.trim().take(120)
            return r.basarili
        }
        var vpn: Intent? = null

        // İnternet
        if (shizuku) {
            sh("cmd", "connectivity", "set-chain3-enabled", "true")
            if (sh("cmd", "connectivity", "set-package-networking-enabled", (!a.internet).toString(), pkg) && a.internet) ok += t("internet kesildi", "internet cut")
            if (NetBlock.isBlocked(ctx, pkg)) vpn = NetBlock.set(ctx, pkg, false)
        } else {
            vpn = NetBlock.set(ctx, pkg, a.internet)
            if (a.internet) ok += t("internet kesildi (yerel VPN)", "internet cut (local VPN)")
        }
        if (!shizuku) {
            if (a.izinler || a.arkaPlan || a.askida) err += t("İzin, arka plan ve askıya alma için Shizuku gerekli.", "Shizuku is needed for permissions, background and suspend.")
            return Rapor(ok, err, vpn)
        }

        // İzinler
        val perms = kilitlenebilirIzinler(ctx, pkg)
        if (a.izinler) {
            perms.forEach { p ->
                sh("pm", "revoke", pkg, p)
                sh("pm", "set-permission-flags", pkg, p, "user-fixed")
                IZINLER[p].orEmpty().forEach { op -> sh("appops", "set", pkg, op, "ignore") }
            }
            EK_APPOPS.forEach { op -> sh("appops", "set", pkg, op, "ignore") }
            ok += t("${perms.size} izin kapatıldı", "${perms.size} permissions turned off")
        } else if (eski?.izinler == true) {
            perms.forEach { p ->
                sh("pm", "clear-permission-flags", pkg, p, "user-fixed")
                IZINLER[p].orEmpty().forEach { op -> sh("appops", "set", pkg, op, "default") }
            }
            EK_APPOPS.forEach { op -> sh("appops", "set", pkg, op, "default") }
            ok += t("izin kilidi kaldırıldı (izinleri uygulama yeniden isteyebilir)", "permission lock removed (the app can ask again)")
        }

        // Arka plan
        if (a.arkaPlan) {
            ARKA_PLAN_APPOPS.forEach { op -> sh("appops", "set", pkg, op, "ignore") }
            sh("am", "set-standby-bucket", pkg, "restricted")
            sh("am", "force-stop", pkg)
            ok += t("arka planda çalışma kapatıldı", "background running turned off")
        } else if (eski?.arkaPlan == true) {
            ARKA_PLAN_APPOPS.forEach { op -> sh("appops", "set", pkg, op, "default") }
            sh("am", "set-standby-bucket", pkg, "active")
        }

        // Askıya alma
        if (a.askida) { if (sh("pm", "suspend", pkg)) ok += t("askıya alındı", "suspended") }
        else if (eski?.askida == true) sh("pm", "unsuspend", pkg)

        return Rapor(ok, err.distinct(), vpn)
    }

    /** Korumayı tamamen kaldırır (her katmanı geri alır). */
    suspend fun kaldir(ctx: Context, pkg: String): Rapor {
        val r = uygula(ctx, pkg, Ayar(internet = false, izinler = false, arkaPlan = false, askida = false))
        if (Kabuk.durum(ctx) == Kabuk.Durum.HAZIR) Kabuk.calistir("cmd", "connectivity", "set-package-networking-enabled", "true", pkg)
        prefs(ctx).edit().remove("pkg:$pkg").apply()
        return r
    }

    /** Askıdaki uygulamayı çözüp açar ("askıda" ayarı korunur; tekrar askıya almak için ekrandaki düğme). */
    suspend fun ac(ctx: Context, pkg: String): Boolean {
        val a = ayar(ctx, pkg)
        if (a?.askida == true && Kabuk.durum(ctx) == Kabuk.Durum.HAZIR) {
            Kabuk.calistir("pm", "unsuspend", pkg)
            prefs(ctx).edit().putString("pkg:$pkg", a.copy(askida = false).json()).apply()
        }
        val launch = ctx.packageManager.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return false
        return runCatching { ctx.startActivity(launch); true }.getOrDefault(false)
    }

    /** V20: tüm korumaları kaldırır; önceki ayarlar "Geri al" için saklanır. Kaldırılan uygulama sayısını döndürür. */
    suspend fun topluKaldir(ctx: Context): Int {
        val hepsi = korunanlar(ctx)
        if (hepsi.isEmpty()) return 0
        val yedek = JSONObject().apply { hepsi.forEach { (p, a) -> put(p, a.json()) } }.toString()
        prefs(ctx).edit().putString(GERI_AL, yedek).apply()
        hepsi.keys.forEach { kaldir(ctx, it) }
        return hepsi.size
    }

    fun geriAlinabilir(ctx: Context): Int = runCatching { JSONObject(prefs(ctx).getString(GERI_AL, null) ?: return 0).length() }.getOrDefault(0)

    /** V20: son toplu kaldırmayı geri alır (kurulu olan uygulamalara aynı korumaları yeniden uygular). */
    suspend fun geriAl(ctx: Context): Pair<Int, Intent?> {
        val o = runCatching { JSONObject(prefs(ctx).getString(GERI_AL, null) ?: return 0 to null) }.getOrNull() ?: return 0 to null
        var n = 0
        var vpn: Intent? = null
        o.keys().forEach { p -> val a = Ayar.of(o.optString(p)) ?: Ayar(); if (kurulu(ctx, p)) { vpn = uygula(ctx, p, a).vpnOnayi ?: vpn; n++ } }
        prefs(ctx).edit().remove(GERI_AL).apply()
        return n to vpn
    }

    /** V20: seçilen uygulamaları askıya alır (diğer ayarları korunur; korunmayanlara varsayılan koruma + askı). */
    suspend fun topluAskiya(ctx: Context, paketler: Collection<String>): Int {
        var n = 0
        paketler.filter { kurulu(ctx, it) }.forEach { p -> uygula(ctx, p, (ayar(ctx, p) ?: Ayar()).copy(askida = true)); n++ }
        return n
    }

    /** İnternet engeli yeniden başlatmada silinen, kurulu korunan uygulamalar. */
    fun internetiBekleyen(ctx: Context): List<String> = korunanlar(ctx).filter { (p, a) -> a.internet && kurulu(ctx, p) }.keys.sorted()

    private const val GERI_AL = "geri_al"

    /** APK Röntgen açılınca: yeniden başlatmada silinen internet kurallarını ve bekleyen "kur ve koru" ayarlarını uygula. */
    suspend fun yenidenUygula(ctx: Context): Int {
        var n = 0
        prefs(ctx).all.keys.filter { it.startsWith("bekle:") }.forEach { k ->
            val pkg = k.removePrefix("bekle:")
            if (kurulu(ctx, pkg)) { uygula(ctx, pkg, Ayar.of(prefs(ctx).getString(k, null)) ?: Ayar()); n++ }
        }
        if (Kabuk.durum(ctx) != Kabuk.Durum.HAZIR) return n
        val list = korunanlar(ctx).filter { (pkg, a) -> a.internet && kurulu(ctx, pkg) }
        if (list.isNotEmpty()) Kabuk.calistir("cmd", "connectivity", "set-chain3-enabled", "true")
        list.keys.forEach { pkg -> Kabuk.calistir("cmd", "connectivity", "set-package-networking-enabled", "false", pkg); n++ }
        return n
    }
}
