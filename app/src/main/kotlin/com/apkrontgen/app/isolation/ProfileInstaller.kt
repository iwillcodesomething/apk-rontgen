package com.apkrontgen.app.isolation

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.apkrontgen.app.BuildConfig
import com.apkrontgen.core.i18n.t

/**
 * Yalnızca GitHub sürümü (REQUEST_INSTALL_PACKAGES izni olan) ve yalnızca yalıtılmış alanın içinde kullanılır:
 * alınan APK'yi Android'in PackageInstaller'ı ile kurar. Android her kurulumda kullanıcıdan onay ister.
 */
object ProfileInstaller {
    const val ACTION_RESULT = "com.apkrontgen.app.action.KURULUM_SONUCU"

    fun canInstall(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    /** Kurulum oturumunu başlatır; sonuç [InstallResultReceiver]'a gelir. */
    fun install(ctx: Context, apk: Uri, title: String) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            ctx.contentResolver.openInputStream(apk).use { input ->
                requireNotNull(input) { t("dosya açılamadı", "couldn't open the file") }
                session.openWrite("base.apk", 0, -1).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(
                ctx, id,
                Intent(ctx, InstallResultReceiver::class.java).setAction(ACTION_RESULT).putExtra(Intent.EXTRA_TITLE, title),
                flags,
            )
            session.commit(pi.intentSender)
        }
    }
}

class InstallResultReceiver : BroadcastReceiver() {
    private fun restoreInstallBlock(ctx: Context) {
        if (PermissionPolicy.installBlockWanted(ctx, BuildConfig.FULL_ISOLATION)) PermissionPolicy.setInstallBlocked(ctx, true, remember = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(Intent.EXTRA_TITLE) ?: t("Uygulama", "App")
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android'in kendi onay ekranı: kullanıcı "Yükle" demeden hiçbir şey kurulmaz.
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { runCatching { context.startActivity(it) } }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                if (!Isolation.isInsideIsolatedProfile(context)) {
                    // V13: "Kur ve koru" (ana profil): koruma ilk açılıştan önce uygulanır.
                    com.apkrontgen.app.flavor.Flavor.afterInstall(context)
                    Toast.makeText(context, t("$title kuruldu; koruma uygulanıyor. APK Röntgen > Ana telefonda koruma.", "$title was installed; protection is being applied. APK Röntgen > Protection on the main phone."), Toast.LENGTH_LONG).show()
                    return
                }
                val denied = PermissionPolicy.applyAll(context)
                NetBlock.refresh(context)
                restoreInstallBlock(context)
                val extra = if (denied > 0) t(" $denied izin bu alanda engellendi.", " $denied permission(s) blocked in this space.") else ""
                Toast.makeText(context, t("$title yalıtılmış alana kuruldu.$extra", "$title was installed in the isolated space.$extra"), Toast.LENGTH_LONG).show()
            }
            else -> {
                restoreInstallBlock(context)
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: t("bilinmeyen hata", "unknown error")
                Toast.makeText(context, t("$title kurulamadı: $msg", "$title couldn't be installed: $msg"), Toast.LENGTH_LONG).show()
            }
        }
    }
}
