package com.apkrontgen.app.isolation

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import android.os.UserManager

/**
 * V7 alan politikaları: APK Röntgen, yalıtılmış alanın yöneticisi (profil sahibi) olarak alandaki
 * uygulamaların kişisel alana ve cihaza erişimini daraltır. Hepsi yalnızca alanın içinde geçerlidir.
 * Her adım ayrı denenir: bir Android sürümünde desteklenmeyen kısıt diğerlerini durdurmaz.
 */
object AreaPolicy {
    private const val PREFS = "alan_politikasi"
    private const val KEY_HARDENED = "sertlestirme_v7"
    private const val KEY_SCREEN = "ekran_goruntusu_engeli"
    private const val KEY_CAMERA = "kamera_kapali"

    /** Varsayılan kısıtlar (kullanıcıya listelenir). */
    val DEFAULT_RESTRICTIONS = listOf(
        UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE to "Alanla kişisel alan arasında kopyala-yapıştır kapalı",
        UserManager.DISALLOW_SHARE_INTO_MANAGED_PROFILE to "Kişisel alandan bu alana paylaşım kapalı (APK Röntgen'in aktarımı hariç)",
        UserManager.DISALLOW_MODIFY_ACCOUNTS to "Bu alana hesap (Google vb.) eklenemez",
        UserManager.DISALLOW_DEBUGGING_FEATURES to "Bu alanda hata ayıklama kapalı",
        UserManager.DISALLOW_SMS to "Bu alandan SMS gönderilemez",
        UserManager.DISALLOW_OUTGOING_CALLS to "Bu alandan arama yapılamaz",
    )

    /** İlk kurulumda ve V6'dan gelen alanlarda bir kez uygulanır. Uygulanan adımları döndürür. */
    fun hardenOnce(ctx: Context): List<String> {
        if (!Isolation.isInsideIsolatedProfile(ctx)) return emptyList()
        val p = prefs(ctx)
        if (p.getBoolean(KEY_HARDENED, false)) return emptyList()
        val done = harden(ctx)
        p.edit().putBoolean(KEY_HARDENED, true).apply()
        return done
    }

    fun harden(ctx: Context): List<String> {
        val dpm = dpm(ctx)
        val admin = Isolation.adminComponent(ctx)
        val done = mutableListOf<String>()
        DEFAULT_RESTRICTIONS.forEach { (key, label) ->
            if (runCatching { dpm.addUserRestriction(admin, key) }.isSuccess) done += label
        }
        // Yalnızca sistemle gelen erişilebilirlik hizmetleri ve klavyeler: alandaki bir uygulama ekranı okuyan
        // bir hizmet veya yazdıklarınızı gören bir klavye olarak devreye giremez.
        if (runCatching { dpm.setPermittedAccessibilityServices(admin, emptyList()) }.getOrDefault(false))
            done += "Bu alandaki uygulamalar erişilebilirlik hizmeti olarak çalışamaz"
        if (runCatching { dpm.setPermittedInputMethods(admin, emptyList()) }.getOrDefault(false))
            done += "Bu alanda yalnızca sistem klavyesi kullanılabilir"
        runCatching { dpm.setCrossProfileContactsSearchDisabled(admin, true) }
        runCatching { dpm.setCrossProfileCallerIdDisabled(admin, true) }
        runCatching { dpm.setBluetoothContactSharingDisabled(admin, true) }
        if (Build.VERSION.SDK_INT >= 29) runCatching { dpm.setCrossProfileCalendarPackages(admin, emptySet()) }
        done += "Rehber ve takvim alanlar arasında paylaşılmaz"
        return done
    }

    fun isScreenCaptureBlocked(ctx: Context) = runCatching { dpm(ctx).getScreenCaptureDisabled(Isolation.adminComponent(ctx)) }.getOrDefault(false)

    fun setScreenCaptureBlocked(ctx: Context, on: Boolean): Boolean = runCatching {
        dpm(ctx).setScreenCaptureDisabled(Isolation.adminComponent(ctx), on)
        prefs(ctx).edit().putBoolean(KEY_SCREEN, on).apply()
        true
    }.getOrDefault(false)

    fun isCameraOff(ctx: Context) = runCatching { dpm(ctx).getCameraDisabled(Isolation.adminComponent(ctx)) }.getOrDefault(false)

    fun setCameraOff(ctx: Context, on: Boolean): Boolean = runCatching {
        dpm(ctx).setCameraDisabled(Isolation.adminComponent(ctx), on)
        prefs(ctx).edit().putBoolean(KEY_CAMERA, on).apply()
        true
    }.getOrDefault(false)

    /** Şu an etkin olan varsayılan kısıtların etiketleri (ekranda gösterilir). */
    fun activeRestrictions(ctx: Context): List<String> = runCatching {
        val r = dpm(ctx).getUserRestrictions(Isolation.adminComponent(ctx))
        DEFAULT_RESTRICTIONS.filter { r.getBoolean(it.first) }.map { it.second }
    }.getOrDefault(emptyList())

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun dpm(ctx: Context) = ctx.getSystemService(DevicePolicyManager::class.java)
}
