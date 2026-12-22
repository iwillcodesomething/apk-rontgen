package com.apkrontgen.app.isolation

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import android.os.UserManager
import com.apkrontgen.core.i18n.t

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
    val DEFAULT_RESTRICTIONS get() = listOf(
        UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE to t("Alanla kişisel alan arasında kopyala-yapıştır kapalı", "Copy and paste between this space and your personal space is off"),
        UserManager.DISALLOW_SHARE_INTO_MANAGED_PROFILE to t("Kişisel alandan bu alana paylaşım kapalı (APK Röntgen'in aktarımı hariç)", "Sharing from your personal space into this space is off (except APK Röntgen's own transfers)"),
        UserManager.DISALLOW_MODIFY_ACCOUNTS to t("Bu alana hesap (Google vb.) eklenemez", "Accounts (Google etc.) can't be added to this space"),
        UserManager.DISALLOW_DEBUGGING_FEATURES to t("Bu alanda hata ayıklama kapalı", "Debugging is off in this space"),
        UserManager.DISALLOW_SMS to t("Bu alandan SMS gönderilemez", "SMS can't be sent from this space"),
        UserManager.DISALLOW_OUTGOING_CALLS to t("Bu alandan arama yapılamaz", "Calls can't be made from this space"),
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
            done += t("Bu alandaki uygulamalar erişilebilirlik hizmeti olarak çalışamaz", "Apps in this space can't act as an accessibility service")
        if (runCatching { dpm.setPermittedInputMethods(admin, emptyList()) }.getOrDefault(false))
            done += t("Bu alanda yalnızca sistem klavyesi kullanılabilir", "Only the system keyboard can be used in this space")
        runCatching { dpm.setCrossProfileContactsSearchDisabled(admin, true) }
        runCatching { dpm.setCrossProfileCallerIdDisabled(admin, true) }
        runCatching { dpm.setBluetoothContactSharingDisabled(admin, true) }
        if (Build.VERSION.SDK_INT >= 29) runCatching { dpm.setCrossProfileCalendarPackages(admin, emptySet()) }
        done += t("Rehber ve takvim alanlar arasında paylaşılmaz", "Contacts and calendar aren't shared between spaces")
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
