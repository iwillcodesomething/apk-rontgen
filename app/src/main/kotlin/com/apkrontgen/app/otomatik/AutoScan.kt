package com.apkrontgen.app.otomatik

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.apkrontgen.app.MainActivity
import com.apkrontgen.app.R
import com.apkrontgen.app.analysis.RuleSets
import com.apkrontgen.app.history.HistoryStore
import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.core.i18n.t
import com.apkrontgen.rules.AutoScanPolicy
import com.apkrontgen.rules.ReportBuilder
import com.apkrontgen.rules.ScanContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * V17: yeni kurulan veya güncellenen uygulamaları otomatik tarar. İnternet yok; her şey telefonda.
 *
 * Android 8+ kurulum yayınlarını (PACKAGE_ADDED) uyuyan uygulamalara iletmez. Bu yüzden sistemin "değişen paketler"
 * listesi ([PackageManager.getChangedPackages]) tek bir periyodik işle (JobScheduler, en sık 15 dakikada bir, yeniden
 * başlatmada korunur) okunur. Uygulama açıkken kurulum yayını da dinlenir ve tarama hemen başlar.
 */
object AutoScan {
    const val ACTION_OPEN_REPORT = "com.apkrontgen.app.OTOMATIK_RAPOR"
    const val EXTRA_PACKAGE = "paket"
    private const val JOB_PERIODIC = 4201
    private const val JOB_NOW = 4202
    private const val CHANNEL_ALERT = "otomatik-uyari"
    private const val CHANNEL_INFO = "otomatik-bilgi"
    private const val KEY_ENABLED = "acik"
    private const val KEY_SEQ = "sira"
    private const val KEY_BOOT = "acilis"
    private const val KEY_PENDING = "bekleyen"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("otomatik", Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context) = prefs(ctx).getBoolean(KEY_ENABLED, true)

    fun setEnabled(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, on).apply()
        if (on) schedule(ctx) else ctx.getSystemService(JobScheduler::class.java).run { cancel(JOB_PERIODIC); cancel(JOB_NOW) }
    }

    /** Uygulama açılışında çağrılır; iş zaten kuruluysa dokunmaz. İlk kurulumda mevcut uygulamalar taranmaz (taban çizgisi). */
    fun schedule(ctx: Context) {
        if (!isEnabled(ctx)) return
        val js = ctx.getSystemService(JobScheduler::class.java)
        if (prefs(ctx).getInt(KEY_SEQ, -1) < 0) baseline(ctx)
        if (js.getPendingJob(JOB_PERIODIC) != null) return
        js.schedule(
            JobInfo.Builder(JOB_PERIODIC, ComponentName(ctx, AutoScanJob::class.java))
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build(),
        )
    }

    /** Uygulama açıkken gelen kurulum yayını: tek seferlik işi hemen çalıştır. */
    fun runSoon(ctx: Context) {
        if (!isEnabled(ctx)) return
        ctx.getSystemService(JobScheduler::class.java).schedule(
            JobInfo.Builder(JOB_NOW, ComponentName(ctx, AutoScanJob::class.java)).setOverrideDeadline(2_000).build(),
        )
    }

    private fun bootCount(ctx: Context): Int = runCatching { Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(-1)

    private fun baseline(ctx: Context) {
        val seq = ctx.packageManager.getChangedPackages(0)?.sequenceNumber ?: 0
        prefs(ctx).edit().putInt(KEY_SEQ, seq).putInt(KEY_BOOT, bootCount(ctx)).apply()
    }

    /** Son çalıştırmadan beri değişen paketleri tarar. Arka plan iş parçacığında çağrılır. */
    fun scanChanges(ctx: Context) {
        if (!isEnabled(ctx)) return
        val p = prefs(ctx)
        val pm = ctx.packageManager
        val boot = bootCount(ctx)
        // Sıra numarası telefon yeniden başlayınca sıfırlanır.
        val since = if (p.getInt(KEY_BOOT, boot) != boot) 0 else p.getInt(KEY_SEQ, 0).coerceAtLeast(0)
        val changed = pm.getChangedPackages(since)
        val pending = p.getString(KEY_PENDING, "")!!.split(',').filter { it.isNotBlank() }
        val ruleSet = RuleSets.get(ctx)
        val candidates = changed?.packageNames.orEmpty().map { pkg ->
            val ai = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
            AutoScanPolicy.Candidate(
                packageName = pkg,
                installed = ai != null,
                untouchedSystem = ai != null && ai.flags and ApplicationInfo.FLAG_SYSTEM != 0 && ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0,
                alreadyScanned = ai != null && alreadyScanned(ctx, pkg, ruleSet.version),
            )
        }
        val (now, later) = AutoScanPolicy.queue(candidates, ctx.packageName, pending)
        p.edit().putInt(KEY_SEQ, changed?.sequenceNumber ?: p.getInt(KEY_SEQ, 0)).putInt(KEY_BOOT, boot)
            .putString(KEY_PENDING, (now + later).joinToString(",")).apply()
        val quiet = mutableListOf<Pair<String, String>>()
        for (pkg in now) {
            val ai = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
            if (ai != null) runCatching {
                val pi = pm.getPackageInfo(pkg, 0)
                val name = pm.getApplicationLabel(ai).toString()
                val facts = ApkAnalyzer.analyze(File(ai.sourceDir), name, ai.splitSourceDirs.orEmpty().map(::File)).facts
                val report = ReportBuilder.build(facts, ruleSet, ScanContext(true, installerOf(pm, pkg)))
                HistoryStore.record(ctx, report, fromInstalled = true)
                val n = AutoScanPolicy.notice(report, name, updated = pi.lastUpdateTime > pi.firstInstallTime + 1000)
                if (n.outcome == AutoScanPolicy.Outcome.NO_SIGNS) quiet += pkg to name else notify(ctx, pkg, n)
            }
            // Taranan (veya taranamayan) paket kuyruktan çıkar.
            val left = p.getString(KEY_PENDING, "")!!.split(',').filter { it.isNotBlank() && it != pkg }
            p.edit().putString(KEY_PENDING, left.joinToString(",")).apply()
        }
        if (quiet.isNotEmpty()) notifyQuiet(ctx, quiet)
        if (later.isNotEmpty()) runSoon(ctx)
    }

    private fun alreadyScanned(ctx: Context, pkg: String, rules: String): Boolean {
        val last = HistoryStore.scans(ctx, pkg).maxByOrNull { it.scannedAt } ?: return false
        return last.fromInstalled && last.rulesVersion == rules && last.installedUpdateTime != null &&
            last.installedUpdateTime == HistoryStore.installedUpdateTime(ctx, pkg)
    }

    private fun installerOf(pm: PackageManager, pkg: String): String? = runCatching {
        if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
        else @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
    }.getOrNull()

    private fun channels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ALERT) == null) nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERT, t("Şüpheli yeni uygulamalar", "Suspicious new apps"), NotificationManager.IMPORTANCE_HIGH),
        )
        if (nm.getNotificationChannel(CHANNEL_INFO) == null) nm.createNotificationChannel(
            NotificationChannel(CHANNEL_INFO, t("Otomatik tarama sonuçları", "Automatic scan results"), NotificationManager.IMPORTANCE_LOW),
        )
    }

    private fun openReport(ctx: Context, pkg: String?): PendingIntent = PendingIntent.getActivity(
        ctx, pkg?.hashCode() ?: 0,
        Intent(ctx, MainActivity::class.java).setAction(ACTION_OPEN_REPORT).putExtra(EXTRA_PACKAGE, pkg)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @android.annotation.SuppressLint("MissingPermission")
    private fun notify(ctx: Context, pkg: String, n: AutoScanPolicy.Notice) {
        channels(ctx)
        val b = NotificationCompat.Builder(ctx, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(n.title)
            .setContentText(n.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.text))
            .setAutoCancel(true)
            .setContentIntent(openReport(ctx, pkg))
        val nm = NotificationManagerCompat.from(ctx)
        if (nm.areNotificationsEnabled()) nm.notify(pkg.hashCode(), b.build())
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun notifyQuiet(ctx: Context, apps: List<Pair<String, String>>) {
        channels(ctx)
        val names = apps.map { it.second }
        val text = if (names.size == 1) t("${names[0]}: zararlı yazılım belirtisi bulunmadı. Bu, zararsız olduğunu kanıtlamaz.",
            "${names[0]}: no signs of malware found. This doesn't prove it is harmless.")
        else t("${names.size} uygulamada zararlı yazılım belirtisi bulunmadı: ${names.joinToString()}. Bu, zararsız olduklarını kanıtlamaz.",
            "No signs of malware in ${names.size} apps: ${names.joinToString()}. This doesn't prove they are harmless.")
        val b = NotificationCompat.Builder(ctx, CHANNEL_INFO)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(t("Yeni uygulamalar tarandı", "New apps scanned"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openReport(ctx, apps.singleOrNull()?.first))
        val nm = NotificationManagerCompat.from(ctx)
        if (nm.areNotificationsEnabled()) nm.notify(4203, b.build())
    }

    /** Uygulama açıkken kurulum/güncelleme yayınını dinler (uyuyan uygulamaya bu yayın gelmez; periyodik iş onu kapsar). */
    fun listenWhileRunning(ctx: Context) {
        val f = android.content.IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REPLACED); addDataScheme("package")
        }
        val r = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (i.action == Intent.ACTION_PACKAGE_ADDED && i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
                runSoon(c)
            }
        }
        androidx.core.content.ContextCompat.registerReceiver(ctx, r, f, androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
    }
}

/** Tek iş: değişen paketleri sırayla tarar (aynı anda tek tarama). */
class AutoScanJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            synchronized(AutoScan) { runCatching { AutoScan.scanChanges(applicationContext) } }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
