package com.apkrontgen.app.history

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.apkrontgen.rules.HistoryRepository
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.ScanSummary
import com.apkrontgen.rules.VersionDiff
import java.io.File

/**
 * V8 tarama geçmişi: her tarama özeti uygulamanın kendi klasöründe JSON olarak tutulur
 * (`files/gecmis/<paket>/<zaman>.json`). Yedeklenmez (data_extraction_rules), cihaz dışına çıkmaz.
 * Dosya düzeni ve kurallar [HistoryRepository]'de (V26: testlenebilir); burada yalnızca Android bağlantısı var.
 */
object HistoryStore {
    private fun repo(ctx: Context) = HistoryRepository(File(ctx.filesDir, "gecmis"))

    @Synchronized
    fun record(ctx: Context, report: Report, fromInstalled: Boolean = false): ScanSummary? = runCatching {
        val pkg = report.facts.manifest.packageName.ifBlank { return null }
        val updateTime = if (fromInstalled) installedUpdateTime(ctx, pkg) else null
        repo(ctx).record(ScanSummary.of(report, System.currentTimeMillis(), fromInstalled, updateTime))
    }.getOrNull()

    /** Bir paketin taramaları, yeniden eskiye. */
    fun scans(ctx: Context, pkg: String): List<ScanSummary> = repo(ctx).scans(pkg)

    /** Her paketin son taraması, yeniden eskiye. */
    fun latestPerPackage(ctx: Context): List<ScanSummary> = repo(ctx).latestPerPackage()

    /** Bu raporun, aynı paketin farklı bir dosyasıyla yapılmış önceki taramaya göre farkı (yoksa null). */
    fun diffWithPrevious(ctx: Context, report: Report): VersionDiff? =
        repo(ctx).diffWithPrevious(ScanSummary.of(report, System.currentTimeMillis()))

    fun clear(ctx: Context) = repo(ctx).clear()

    fun deletePackage(ctx: Context, pkg: String) = repo(ctx).deletePackage(pkg)

    /**
     * Kurulu ve daha önce taranmış uygulamalardan, son taramadan sonra güncellenenler.
     * Uygulama açılışında kontrol edilir (Android, başka uygulamaların güncellenme yayınını artık uygulamalara iletmiyor).
     */
    fun updatedSinceLastScan(ctx: Context): List<ScanSummary> = repo(ctx).updatedSinceLastScan { installedUpdateTime(ctx, it) }

    private fun packageInfo(ctx: Context, pkg: String) = runCatching {
        if (Build.VERSION.SDK_INT >= 33) ctx.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        else @Suppress("DEPRECATION") ctx.packageManager.getPackageInfo(pkg, 0)
    }.getOrNull()

    fun installedUpdateTime(ctx: Context, pkg: String): Long? = packageInfo(ctx, pkg)?.lastUpdateTime
}
