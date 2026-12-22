package com.apkrontgen.app.isolation

import com.apkrontgen.app.BuildConfig
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.UserHandle
import android.os.UserManager
import androidx.core.content.FileProvider
import java.io.File
import com.apkrontgen.core.i18n.t

/**
 * Yalıtılmış alan (iş profili) yardımcıları.
 *
 * Model: APK Röntgen, Android'in iş profili altyapısıyla ayrı bir "yalıtılmış alan" kurar ve orada profil sahibi olur.
 * Kişisel profildeki uygulama yalnızca profili kurar, oradaki kopyasını açar ve APK'yi oraya aktarır;
 * yönetim (dondur/çöz/sil) profilin içindeki APK Röntgen'den yapılır. Shelter'ın (GPL-3.0) kodu kullanılmamıştır.
 */
object Isolation {
    const val ACTION_RECEIVE_APK = "com.apkrontgen.app.action.YALITIM_APK_AL"
    const val EXTRA_NO_INTERNET = "com.apkrontgen.app.extra.INTERNETSIZ"
    const val SECURE_FOLDER_PACKAGE = "com.samsung.knox.securefolder"
    private val PROFILE_NAME get() = t("APK Röntgen alanı", "APK Röntgen space")

    private fun dpm(ctx: Context) = ctx.getSystemService(DevicePolicyManager::class.java)

    /** Bu süreç, APK Röntgen'in kurduğu yalıtılmış profilin içinde mi çalışıyor? */
    fun isInsideIsolatedProfile(ctx: Context): Boolean = dpm(ctx).isProfileOwnerApp(ctx.packageName)

    /** Kişisel profilden bakınca: APK Röntgen'in kopyasının çalıştığı başka bir profil (yalıtılmış alan) var mı? */
    fun isolatedProfile(ctx: Context): UserHandle? {
        val um = ctx.getSystemService(UserManager::class.java)
        val la = ctx.getSystemService(LauncherApps::class.java)
        val me = android.os.Process.myUserHandle()
        return um.userProfiles.firstOrNull { u ->
            u != me && runCatching { la.getActivityList(ctx.packageName, u).isNotEmpty() }.getOrDefault(false)
        }
    }

    enum class OtherProfileKind { WORK, PRIVATE_SPACE, CLONE, OTHER }

    /**
     * Kişisel kullanıcının APK Röntgen'e ait olmayan diğer profilleri (ör. şirketin iş profili, Shelter/Island,
     * Android'in Özel alanı). Android cihaz başına tek iş profiline izin verdiği için kurulum öncesi söylenir.
     */
    fun otherProfiles(ctx: Context): List<OtherProfileKind> {
        val um = ctx.getSystemService(UserManager::class.java)
        val la = ctx.getSystemService(LauncherApps::class.java)
        val me = android.os.Process.myUserHandle()
        val ours = isolatedProfile(ctx)
        return um.userProfiles.filter { it != me && it != ours }.map { u ->
            val type = if (Build.VERSION.SDK_INT >= 35) runCatching { la.getLauncherUserInfo(u)?.userType }.getOrNull() else null
            when (type) {
                null, "android.os.usertype.profile.MANAGED" -> OtherProfileKind.WORK
                "android.os.usertype.profile.PRIVATE" -> OtherProfileKind.PRIVATE_SPACE
                "android.os.usertype.profile.CLONE" -> OtherProfileKind.CLONE
                else -> OtherProfileKind.OTHER
            }
        }
    }

    /** Cihaz iş profili kurmaya izin veriyor mu (ör. zaten başka bir iş profili varsa izin vermez). */
    fun canProvision(ctx: Context): Boolean =
        dpm(ctx).isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)

    fun provisioningIntent(ctx: Context): Intent =
        Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
            .putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, AdminReceiver.component(ctx))
            // Dosyalar, tarayıcı gibi sistem uygulamaları profilde kalsın (APK'yi profil içinden açabilmek için).
            .putExtra(DevicePolicyManager.EXTRA_PROVISIONING_LEAVE_ALL_SYSTEM_APPS_ENABLED, true)

    /** Profil içinde, kurulum bitince çağrılır (iki kez çağrılması zararsızdır). */
    fun finishProfileSetup(ctx: Context) {
        val dpm = dpm(ctx)
        if (!dpm.isProfileOwnerApp(ctx.packageName)) return
        val admin = AdminReceiver.component(ctx)
        runCatching { dpm.setProfileName(admin, PROFILE_NAME) }
        // Kişisel profildeki APK Röntgen, APK'yi bu profile aktarabilsin.
        runCatching {
            dpm.addCrossProfileIntentFilter(
                admin,
                IntentFilter(ACTION_RECEIVE_APK).apply { addCategory(Intent.CATEGORY_DEFAULT); addDataType("application/vnd.android.package-archive") },
                DevicePolicyManager.FLAG_PARENT_CAN_ACCESS_MANAGED,
            )
        }
        // V7: GitHub sürümünde bu alandaki uygulamaların başka APK kurması varsayılan olarak kapalı
        // (APK Röntgen kendi kurulumları sırasında geçici olarak açar).
        if (PermissionPolicy.installBlockWanted(ctx, BuildConfig.FULL_ISOLATION)) PermissionPolicy.setInstallBlocked(ctx, true, remember = false)
        // V7 alan politikaları (kopyala-yapıştır, paylaşım, hesap, erişilebilirlik, klavye...).
        AreaPolicy.hardenOnce(ctx)
        runCatching { dpm.setProfileEnabled(admin) }
    }

    /** Kişisel profilden yalıtılmış alandaki APK Röntgen'i açar. */
    fun openIsolatedApp(ctx: Context, profile: UserHandle): Boolean {
        val la = ctx.getSystemService(LauncherApps::class.java)
        val activity = la.getActivityList(ctx.packageName, profile).firstOrNull() ?: return false
        return runCatching { la.startMainActivity(activity.componentName, profile, null, null); true }.getOrDefault(false)
    }

    /**
     * APK'yi yalıtılmış alana aktarır: dosya geçici olarak paylaşılır, profil içindeki APK Röntgen onu alır.
     * Kurulum kullanıcının onayıyla profil içinde yapılır.
     */
    fun sendApkToProfile(
        ctx: Context,
        source: File,
        displayName: String,
        packageName: String? = null,
        denyPermissions: List<String> = emptyList(),
        noInternet: Boolean = false,
    ): Boolean {
        val dir = File(ctx.cacheDir, "yalitim").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").let { if (it.endsWith(".apk", true)) it else "$it.apk" }
        val copy = File(dir, safeName)
        source.copyTo(copy, overwrite = true)
        val uri: Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.yalitim", copy)
        val intent = Intent(ACTION_RECEIVE_APK)
            .addCategory(Intent.CATEGORY_DEFAULT)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .putExtra(Intent.EXTRA_TITLE, displayName)
            .putExtra(PermissionPolicy.EXTRA_PACKAGE, packageName)
            .putExtra(PermissionPolicy.EXTRA_DENY, denyPermissions.toTypedArray())
            .putExtra(EXTRA_NO_INTERNET, noInternet)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            ctx.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    /** Kişisel taraftan: alandaki açılabilir uygulamalar (APK Röntgen'in kendisi hariç). */
    data class AreaLaunchable(val label: String, val component: ComponentName, val packageName: String)

    fun listAreaApps(ctx: Context, profile: UserHandle): List<AreaLaunchable> {
        val la = ctx.getSystemService(LauncherApps::class.java)
        return runCatching { la.getActivityList(null, profile) }.getOrDefault(emptyList())
            .filter { it.applicationInfo.packageName != ctx.packageName }
            .filter { it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .map { AreaLaunchable(it.label.toString(), it.componentName, it.applicationInfo.packageName) }
            .sortedBy { it.label.lowercase() }
    }

    fun launchInArea(ctx: Context, app: AreaLaunchable, profile: UserHandle): Boolean {
        val la = ctx.getSystemService(LauncherApps::class.java)
        return runCatching { la.startMainActivity(app.component, profile, null, null); true }.getOrDefault(false)
    }

    // ---- Profil içindeki yönetim ----

    data class IsolatedApp(val packageName: String, val label: String, val frozen: Boolean)

    fun listIsolatedApps(ctx: Context): List<IsolatedApp> {
        val pm = ctx.packageManager
        val dpm = dpm(ctx)
        val admin = AdminReceiver.component(ctx)
        @Suppress("DEPRECATION")
        val flags = PackageManager.MATCH_UNINSTALLED_PACKAGES
        val apps = if (Build.VERSION.SDK_INT >= 33) pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(flags.toLong()))
        else pm.getInstalledApplications(flags)
        return apps.asSequence()
            .filter { it.packageName != ctx.packageName }
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .filter { it.flags and ApplicationInfo.FLAG_INSTALLED != 0 }
            .map { ai ->
                IsolatedApp(
                    ai.packageName,
                    runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(ai.packageName),
                    runCatching { dpm.isApplicationHidden(admin, ai.packageName) }.getOrDefault(false),
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    /** Dondur: uygulama gizlenir, çalışamaz, verisi korunur. Çöz: geri gelir. */
    fun setFrozen(ctx: Context, pkg: String, frozen: Boolean): Boolean =
        runCatching { dpm(ctx).setApplicationHidden(AdminReceiver.component(ctx), pkg, frozen) }.getOrDefault(false)

    /** Kaldırma onay ekranını açar (sistem kullanıcıya sorar). */
    fun uninstallIntent(pkg: String): Intent =
        Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Yalıtılmış alanı (iş profilini) içindeki her şeyle birlikte siler. Yalnızca profil içinden çağrılabilir. */
    fun removeIsolatedProfile(ctx: Context) {
        @Suppress("DEPRECATION")
        dpm(ctx).wipeData(0)
    }

    // ---- Samsung Güvenli Klasör ----

    fun hasSecureFolder(ctx: Context): Boolean =
        runCatching { ctx.packageManager.getPackageInfo(SECURE_FOLDER_PACKAGE, 0); true }.getOrDefault(false)

    fun openSecureFolder(ctx: Context): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(SECURE_FOLDER_PACKAGE) ?: return false
        return runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    }

    fun adminComponent(ctx: Context): ComponentName = AdminReceiver.component(ctx)
}
