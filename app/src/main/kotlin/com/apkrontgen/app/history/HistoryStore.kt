package com.apkrontgen.app.history

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.RuleJson
import com.apkrontgen.rules.ScanSummary
import com.apkrontgen.rules.VersionDiff
import java.io.File

/**
 * V8 tarama geçmişi: her tarama özeti uygulamanın kendi klasöründe JSON olarak tutulur
 * (`files/gecmis/<paket>/<zaman>.json`). Yedeklenmez (data_extraction_rules), cihaz dışına çıkmaz.
 * Aynı dosyanın (SHA-256) art arda taranması yeni kayıt açmaz; paket başına en fazla [MAX_PER_PACKAGE] kayıt.
 */
object HistoryStore {
    private const val MAX_PER_PACKAGE = 20
    private const val MAX_PACKAGES = 500

    private fun root(ctx: Context) = File(ctx.filesDir, "gecmis")
    private fun dir(ctx: Context, pkg: String) = File(root(ctx), pkg.replace(Regex("[^A-Za-z0-9._]"), "_"))

    @Synchronized
    fun record(ctx: Context, report: Report, fromInstalled: Boolean = false): ScanSummary? = runCatching {
        val pkg = report.facts.manifest.packageName.ifBlank { return null }
        val updateTime = if (fromInstalled) installedUpdateTime(ctx, pkg) else null
        val s = ScanSummary.of(report, System.currentTimeMillis(), fromInstalled, updateTime)
        val last = scans(ctx, pkg).firstOrNull()
        // Aynı dosya ve aynı kurallar: kayıt yenilenmez (geçmiş şişmesin).
        if (last != null && last.sha256 == s.sha256 && last.rulesVersion == s.rulesVersion) return last
        val d = dir(ctx, pkg).apply { mkdirs() }
        File(d, "${s.scannedAt}.json").writeText(RuleJson.json.encodeToString(ScanSummary.serializer(), s))
        d.listFiles()?.sortedByDescending { it.name }?.drop(MAX_PER_PACKAGE)?.forEach { it.delete() }
        trimPackages(ctx)
        s
    }.getOrNull()

    /** Bir paketin taramaları, yeniden eskiye. */
    fun scans(ctx: Context, pkg: String): List<ScanSummary> =
        dir(ctx, pkg).listFiles { f -> f.name.endsWith(".json") }.orEmpty()
            .sortedByDescending { it.name }
            .mapNotNull { f -> runCatching { RuleJson.json.decodeFromString(ScanSummary.serializer(), f.readText()) }.getOrNull() }

    /** Her paketin son taraması, yeniden eskiye. */
    fun latestPerPackage(ctx: Context): List<ScanSummary> =
        root(ctx).listFiles { f -> f.isDirectory }.orEmpty().mapNotNull { d ->
            d.listFiles { f -> f.name.endsWith(".json") }.orEmpty().maxByOrNull { it.name }
                ?.let { runCatching { RuleJson.json.decodeFromString(ScanSummary.serializer(), it.readText()) }.getOrNull() }
        }.sortedByDescending { it.scannedAt }

    /** Bu raporun, aynı paketin farklı bir dosyasıyla yapılmış önceki taramaya göre farkı (yoksa null). */
    fun diffWithPrevious(ctx: Context, report: Report): VersionDiff? {
        val pkg = report.facts.manifest.packageName
        val current = ScanSummary.of(report, System.currentTimeMillis())
        val prev = scans(ctx, pkg).firstOrNull { it.sha256 != current.sha256 } ?: return null
        return VersionDiff.compare(prev, current)
    }

    fun clear(ctx: Context) { root(ctx).deleteRecursively() }

    fun deletePackage(ctx: Context, pkg: String) { dir(ctx, pkg).deleteRecursively() }

    /**
     * Kurulu ve daha önce taranmış uygulamalardan, son taramadan sonra güncellenenler.
     * Uygulama açılışında kontrol edilir (Android, başka uygulamaların güncellenme yayınını artık uygulamalara iletmiyor).
     */
    fun updatedSinceLastScan(ctx: Context): List<ScanSummary> =
        latestPerPackage(ctx).filter { s ->
            val t = installedUpdateTime(ctx, s.packageName) ?: return@filter false
            t > (s.installedUpdateTime ?: s.scannedAt)
        }

    private fun trimPackages(ctx: Context) {
        val dirs = root(ctx).listFiles { f -> f.isDirectory }.orEmpty()
        if (dirs.size <= MAX_PACKAGES) return
        dirs.sortedBy { d -> d.listFiles()?.maxOfOrNull { it.name } ?: "" }.take(dirs.size - MAX_PACKAGES).forEach { it.deleteRecursively() }
    }

    private fun packageInfo(ctx: Context, pkg: String) = runCatching {
        if (Build.VERSION.SDK_INT >= 33) ctx.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        else @Suppress("DEPRECATION") ctx.packageManager.getPackageInfo(pkg, 0)
    }.getOrNull()

    fun installedUpdateTime(ctx: Context, pkg: String): Long? = packageInfo(ctx, pkg)?.lastUpdateTime
}
