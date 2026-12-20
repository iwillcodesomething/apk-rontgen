package com.apkrontgen.app.isolation

import android.app.Activity
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Yalıtılmış iş profilinin yöneticisi (profil sahibi). Yalnızca APK Röntgen'in kurduğu profilin içinde etkindir;
 * kişisel profilde hiçbir yönetici yetkisi kullanılmaz.
 */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        Isolation.finishProfileSetup(context)
        // Profil içindeki APK Röntgen'i açıp kullanıcıya yalıtılmış alanı göster.
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(it) }
        }
    }

    companion object {
        fun component(context: Context) = ComponentName(context, AdminReceiver::class.java)
    }
}

/**
 * Android 12+ kurulum akışı: sistem, profil türünü bu ekrandan sorar. Yalnızca iş profili (yalıtılmış alan) desteklenir.
 */
class GetProvisioningModeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val result = Intent().putExtra(DevicePolicyManager.EXTRA_PROVISIONING_MODE, DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE)
        setResult(RESULT_OK, result)
        finish()
    }
}

/** Android 12+ kurulum akışının son adımı (profilin içinde çalışır): profil ayarlarını tamamlar. */
class PolicyComplianceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Isolation.finishProfileSetup(this)
        setResult(RESULT_OK)
        finish()
    }
}
