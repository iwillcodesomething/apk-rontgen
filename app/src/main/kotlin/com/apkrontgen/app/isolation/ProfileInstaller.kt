package com.apkrontgen.app.isolation

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.widget.Toast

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
                requireNotNull(input) { "dosya açılamadı" }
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
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(Intent.EXTRA_TITLE) ?: "Uygulama"
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android'in kendi onay ekranı: kullanıcı "Yükle" demeden hiçbir şey kurulmaz.
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { runCatching { context.startActivity(it) } }
            }
            PackageInstaller.STATUS_SUCCESS ->
                Toast.makeText(context, "$title yalıtılmış alana kuruldu.", Toast.LENGTH_LONG).show()
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "bilinmeyen hata"
                Toast.makeText(context, "$title kurulamadı: $msg", Toast.LENGTH_LONG).show()
            }
        }
    }
}
