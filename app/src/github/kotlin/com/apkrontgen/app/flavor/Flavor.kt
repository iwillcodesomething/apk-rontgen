package com.apkrontgen.app.flavor

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import com.apkrontgen.app.guard.Koruma
import com.apkrontgen.app.guard.KorumaScreen
import com.apkrontgen.app.isolation.ProfileInstaller
import com.apkrontgen.app.safecopy.SafeCopyScreen as GithubSafeCopyScreen
import com.apkrontgen.rules.Report
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** GitHub sürümü: temizlenmiş kopya (Katman 2) ve V13 ana telefonda koruma (Shizuku) vardır. */
object Flavor {
    const val SAFE_COPY_AVAILABLE = true
    const val GUARD_AVAILABLE = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Composable
    fun SafeCopyScreen(report: Report, source: Uri, onBack: () -> Unit) = GithubSafeCopyScreen(report, source, onBack)

    @Composable
    fun GuardScreen(initialPackage: String?, onBack: () -> Unit) = KorumaScreen(initialPackage, onBack)

    /**
     * "Kur ve koru": APK'yi ana profile kurar; kurulum bitince (ilk açılıştan önce) koruma uygulanır.
     * Bilinmeyen uygulama kurma izni yoksa o ayar ekranının Intent'ini döndürür.
     */
    fun installAndGuard(ctx: Context, apk: Uri, pkg: String, title: String): Intent? {
        if (!ProfileInstaller.canInstall(ctx) && Build.VERSION.SDK_INT >= 26)
            return Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
        Koruma.bekleyen(ctx, pkg)
        ProfileInstaller.install(ctx, apk, title)
        return null
    }

    /** V20: uygulama süreci başlarken (Shizuku bağlanınca korumaları yeniden uygula). */
    fun onAppStart(ctx: Context) = com.apkrontgen.app.guard.YenidenBaslatma.dinle(ctx)

    const val GUARD_ACTION = com.apkrontgen.app.guard.YenidenBaslatma.ACTION_KORUMA

    /** Kurulum sonucu alıcısından: bekleyen korumaları uygula. */
    fun afterInstall(ctx: Context) { val app = ctx.applicationContext; scope.launch { Koruma.yenidenUygula(app) } }
}
