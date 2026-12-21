package com.apkrontgen.app.isolation

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import com.apkrontgen.core.i18n.t

/**
 * V7 "İnternetsiz çalıştır": yalıtılmış alanın içinde yerel bir VPN kurar ve yalnızca seçilen
 * uygulamaların trafiğini ona yönlendirir. VPN hiçbir paketi iletmez; okur ve atar. Böylece seçilen
 * uygulama internete hiç çıkamaz (DNS dahil). APK Röntgen'in INTERNET izni yoktur ve gerekmez:
 * hiçbir soket açılmaz, hiçbir veri cihazdan çıkmaz.
 *
 * V11: yalnızca GitHub sürümünde. Play sürümünde VpnService yoktur (Play'in VPN politikası; bkz. KARARLAR.md).
 */
object NetBlock {
    const val AVAILABLE = true
    private const val PREFS = "internetsiz"
    private const val KEY = "paketler"

    fun blockedPackages(ctx: Context): Set<String> = prefs(ctx).getStringSet(KEY, emptySet()).orEmpty()

    fun isBlocked(ctx: Context, pkg: String) = pkg in blockedPackages(ctx)

    /** Bekleyen tercihi kaydeder (uygulama henüz kurulmamış olabilir). */
    fun remember(ctx: Context, pkg: String, blocked: Boolean) {
        val now = blockedPackages(ctx).toMutableSet().apply { if (blocked) add(pkg) else remove(pkg) }
        prefs(ctx).edit().putStringSet(KEY, now).apply()
    }

    /**
     * Tercihi kaydeder ve VPN'i yeniler. Android'in VPN onayı gerekiyorsa onay ekranının Intent'ini döndürür
     * (alan yöneticisi olarak "her zaman açık VPN" ayarlanabildiyse onay gerekmez).
     */
    fun set(ctx: Context, pkg: String, blocked: Boolean): Intent? {
        remember(ctx, pkg, blocked)
        return refresh(ctx)
    }

    fun refresh(ctx: Context): Intent? {
        // V13: ana profilde de çalışır (Shizuku yokken "ana telefonda koruma"nın internet katmanı).
        // Ana profilde profil sahibi olmadığımız için "her zaman açık" ayarlanamaz; Android bir kez VPN onayı ister.
        val installed = blockedPackages(ctx).filter { isInstalled(ctx, it) }
        val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
        val admin = Isolation.adminComponent(ctx)
        if (installed.isEmpty()) {
            runCatching { dpm.setAlwaysOnVpnPackage(admin, null, false) }
            runCatching { ctx.startService(Intent(ctx, BlackholeVpnService::class.java).setAction(BlackholeVpnService.ACTION_STOP)) }
            return null
        }
        // Profil sahibi olarak her zaman açık VPN: yeniden başlatmada da çalışır, kullanıcı onayı gerektirmez.
        val alwaysOn = runCatching { dpm.setAlwaysOnVpnPackage(admin, ctx.packageName, false); true }.getOrDefault(false)
        if (!alwaysOn) VpnService.prepare(ctx)?.let { return it }
        // Arka plandan (ör. kurulum sonucu) başlatma reddedilebilir; her zaman açık VPN'i sistem zaten başlatır.
        runCatching { ctx.startService(Intent(ctx, BlackholeVpnService::class.java).setAction(BlackholeVpnService.ACTION_START)) }
        return null
    }

    fun isInstalled(ctx: Context, pkg: String) =
        runCatching { ctx.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Seçilen uygulamaların trafiğini alıp atan yerel VPN. Ağa hiçbir paket göndermez. */
class BlackholeVpnService : VpnService() {
    private var tun: ParcelFileDescriptor? = null
    private var drain: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            close(); stopSelf(); return START_NOT_STICKY
        }
        // Sistem "her zaman açık VPN" için hizmeti eylemsiz de başlatabilir.
        establish()
        return START_STICKY
    }

    override fun onRevoke() {
        close(); super.onRevoke()
    }

    override fun onDestroy() {
        close(); super.onDestroy()
    }

    private fun establish() {
        close()
        val pkgs = NetBlock.blockedPackages(this).filter { NetBlock.isInstalled(this, it) }
        // Boş liste "tüm uygulamalar" demektir; bu yüzden hiç uygulama yoksa VPN kurulmaz.
        if (pkgs.isEmpty()) { stopSelf(); return }
        val b = Builder()
            .setSession(t("APK Röntgen alanı: internetsiz", "APK Röntgen space: no internet"))
            .addAddress("10.111.222.1", 32)
            .addRoute("0.0.0.0", 0)
            .addAddress("fd6b:5265:6e74::1", 128)
            .addRoute("::", 0)
            .setBlocking(true)
        var added = 0
        pkgs.forEach { p ->
            try { b.addAllowedApplication(p); added++ } catch (_: PackageManager.NameNotFoundException) {}
        }
        if (added == 0) { stopSelf(); return }
        val fd = runCatching { b.establish() }.getOrNull() ?: return
        tun = fd
        // Gelen paketleri oku ve at: hiçbir şey iletilmez.
        drain = Thread({
            val buf = ByteArray(32 * 1024)
            runCatching { FileInputStream(fd.fileDescriptor).use { s -> while (!Thread.currentThread().isInterrupted && s.read(buf) >= 0) Unit } }
        }, "internetsiz-vpn").apply { isDaemon = true; start() }
    }

    private fun close() {
        drain?.interrupt(); drain = null
        runCatching { tun?.close() }; tun = null
    }

    companion object {
        const val ACTION_START = "com.apkrontgen.app.action.INTERNETSIZ_BASLAT"
        const val ACTION_STOP = "com.apkrontgen.app.action.INTERNETSIZ_DURDUR"
    }
}
