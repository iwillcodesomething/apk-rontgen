package com.apkrontgen.app.analysis

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.ReportBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.apkrontgen.app.history.HistoryStore
import java.io.File
import com.apkrontgen.core.i18n.t

/** Toplu tarama kaynağı: SAF ile seçilen dosya veya telefonda kurulu bir uygulamanın APK'si. */
sealed interface ItemSource {
    data class Document(val uri: Uri) : ItemSource
    data class Installed(val packageName: String, val apkPath: String, val splitPaths: List<String> = emptyList()) : ItemSource
}

sealed interface ItemStatus {
    data object Waiting : ItemStatus
    data object Running : ItemStatus
    /** [restored]: önceki (uygulama kapanmadan önceki) taramadan geri yüklendi; raporu bellekte yok, dokununca yeniden taranır. */
    data class Done(val score: Int, val levelLabel: String, val levelOrdinal: Int, val findings: Int, val trackers: Int, val changes: Int = 0, val restored: Boolean = false) : ItemStatus
    data class Failed(val message: String) : ItemStatus
}

data class BatchItem(val id: String, val title: String, val subtitle: String, val source: ItemSource, val status: ItemStatus = ItemStatus.Waiting)

enum class BatchKind { FOLDER, FILES, INSTALLED }

data class BatchState(
    val kind: BatchKind? = null,
    val title: String = "",
    val items: List<BatchItem> = emptyList(),
    val loading: Boolean = false,
    val running: Boolean = false,
    val includeSystemApps: Boolean = false,
    val message: String? = null,
)

/**
 * Klasör (SAF), çoklu dosya ve kurulu uygulama taramaları. MANAGE_EXTERNAL_STORAGE kullanılmaz.
 * Raporlar bellekte, özetleri tarama geçmişinde (cihazda) tutulur; hiçbir şey cihaz dışına çıkmaz.
 *
 * V12: süreç boyunca tek örnek (ekranın ömrüne bağlı değil). Tarama ekrandan veya uygulamadan çıkınca sürer;
 * [BatchScanService] ilerleme bildirimini gösterir ve "Durdur" ile keser. Uygulama kapanırsa, kurulu uygulama
 * listesi yeniden açıldığında değişmemiş uygulamalar geçmişten "tarandı" olarak gelir; tarama kaldığı yerden sürer.
 */
class BatchViewModel private constructor(private val app: Application) {
    @Suppress("UNCHECKED_CAST") private fun <T> getApplication(): T = app as T
    private val viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    companion object {
        @Volatile private var instance: BatchViewModel? = null
        fun get(ctx: android.content.Context): BatchViewModel =
            instance ?: synchronized(this) { instance ?: BatchViewModel(ctx.applicationContext as Application).also { instance = it } }

        private const val KEY_FOLDER = "klasor"
        const val APK_MIME = "application/vnd.android.package-archive"
        /** V24: bölünmüş APK paketleri. */
        val BUNDLE_EXT = listOf(".apks", ".xapk", ".apkm")
    }

    private val _state = MutableStateFlow(BatchState())
    val state: StateFlow<BatchState> = _state.asStateFlow()

    private val reports = HashMap<String, Report>()
    private var job: Job? = null
    private val prefs get() = getApplication<Application>().getSharedPreferences("tarama", Context.MODE_PRIVATE)

    fun report(id: String): Report? = reports[id]

    /** Daha önce izin verilmiş klasör (uygulama yeniden açılınca tekrar sormamak için). */
    fun savedFolder(): Uri? {
        val s = prefs.getString(KEY_FOLDER, null) ?: return null
        val uri = Uri.parse(s)
        val ok = getApplication<Application>().contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
        return if (ok) uri else null
    }

    fun openFolder(tree: Uri) {
        val ctx = getApplication<Application>()
        runCatching { ctx.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        prefs.edit().putString(KEY_FOLDER, tree.toString()).apply()
        load(BatchKind.FOLDER, t("Klasördeki APK'ler", "APKs in folder")) { listFolder(tree) }
    }

    fun openFiles(uris: List<Uri>) {
        load(BatchKind.FILES, t("Seçilen dosyalar", "Selected files")) {
            uris.map { u -> BatchItem(u.toString(), displayName(u) ?: "dosya.apk", t("Seçilen dosya", "Selected file"), ItemSource.Document(u)) }
        }
    }

    fun openInstalled(includeSystem: Boolean = _state.value.includeSystemApps) {
        _state.update { it.copy(includeSystemApps = includeSystem) }
        load(BatchKind.INSTALLED, t("Kurulu uygulamalar", "Installed apps")) { listInstalled(includeSystem) }
    }

    /** V8: son taramadan sonra güncellenen kurulu uygulamaları açar ve hemen tarar. */
    fun openUpdated(packages: Set<String>) {
        load(BatchKind.INSTALLED, t("Güncellenen uygulamalar", "Updated apps")) { listInstalled(true).filter { it.id.removePrefix("pkg:") in packages } }
    }

    /**
     * V10: tamamlanan taramaların özetini ölçüm için JSON Lines dosyası olarak hazırlar ve paylaşım menüsünü döndürür.
     * Dosyada uygulama adları, sürümleri, izinleri ve bulgular vardır; kullanıcı paylaşmadıkça telefondan çıkmaz.
     */
    fun measurementShareIntent(): Intent? {
        val ctx = getApplication<Application>()
        val pm = ctx.packageManager
        val items = _state.value.items.filter { reports[it.id] != null }
        if (items.isEmpty()) return null
        val appVersion = runCatching { pm.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
        // V32: satır satır, gzip'li; her kayıt taramanın tüm olgularını da taşır (ölçüm güncel kurallarla yeniden yapılabilsin).
        val records = items.asSequence().mapNotNull { item ->
            val r = reports[item.id] ?: return@mapNotNull null
            val pkg = (item.source as? ItemSource.Installed)?.packageName
            val installer = pkg?.let { p ->
                runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(p).installingPackageName
                    else @Suppress("DEPRECATION") pm.getInstallerPackageName(p)
                }.getOrNull()
            }
            val system = pkg?.let { p -> runCatching { pm.getApplicationInfo(p, 0).flags and ApplicationInfo.FLAG_SYSTEM != 0 }.getOrDefault(false) } ?: false
            com.apkrontgen.rules.Measurement.DeviceRecord(com.apkrontgen.rules.ScanSummary.of(r, System.currentTimeMillis(), pkg != null), installer, system, r.facts, appVersion)
        }
        val dir = File(ctx.cacheDir, "paylas").apply { mkdirs() }
        val f = File(dir, "apk-rontgen-olcum-${System.currentTimeMillis()}.jsonl.gz")
        val n = runCatching { f.outputStream().use { com.apkrontgen.rules.Measurement.writeExport(records, it) } }.getOrElse { f.delete(); return null }
        if (n == 0) { f.delete(); return null }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.yalitim", f)
        val send = Intent(Intent.ACTION_SEND).setType("application/gzip").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, f.name.removeSuffix(".jsonl.gz")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, t("Ölçüm dosyasını paylaş", "Share measurement file")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun close() {
        job?.cancel()
        reports.clear()
        _state.value = BatchState(includeSystemApps = _state.value.includeSystemApps)
    }

    fun stop() {
        job?.cancel()
        _state.update { s -> s.copy(running = false, items = s.items.map { if (it.status == ItemStatus.Running) it.copy(status = ItemStatus.Waiting) else it }) }
    }

    /** Tek bir öğeyi (veya [ids] boşsa bekleyenlerin hepsini) sırayla tarar. */
    fun scan(ids: List<String> = emptyList()) {
        if (_state.value.running) return
        val ruleSet = RuleSets.get(getApplication())
        val targets = _state.value.items.filter { if (ids.isEmpty()) it.status !is ItemStatus.Done else it.id in ids }
        if (targets.isEmpty()) return
        _state.update { it.copy(running = true) }
        // Birden çok öğe: ön plan hizmeti tarama sürerken uygulamanın kapatılmasını önler ve ilerleme bildirimini gösterir.
        if (targets.size > 1) BatchScanService.start(app)
        job = viewModelScope.launch {
            for (item in targets) {
                if (!isActive) break
                setStatus(item.id, ItemStatus.Running)
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val facts = when (val src = item.source) {
                            is ItemSource.Installed -> ApkAnalyzer.analyze(File(src.apkPath), item.title, src.splitPaths.map(::File)).facts
                            is ItemSource.Document -> ApkFiles.withCopy(getApplication(), src.uri) { f -> ApkAnalyzer.analyze(f, item.title).facts }
                        }
                        val ctx = (item.source as? ItemSource.Installed)?.let { com.apkrontgen.rules.ScanContext(true, installerOf(it.packageName)) }
                            ?: com.apkrontgen.rules.ScanContext()
                        val r = ReportBuilder.build(facts, ruleSet, ctx)
                        // V8: önceki taramaya göre fark, sonra geçmişe kayıt (yalnızca cihazda).
                        val diff = HistoryStore.diffWithPrevious(getApplication(), r)
                        HistoryStore.record(getApplication(), r, fromInstalled = item.source is ItemSource.Installed)
                        r to (diff?.warnings?.size ?: 0)
                    }
                }
                result.onSuccess { (r, changes) ->
                    reports[item.id] = r
                    setStatus(item.id, ItemStatus.Done(r.score, r.level.label, r.level.ordinal, r.findings.size, r.trackers.size, changes))
                }.onFailure { setStatus(item.id, ItemStatus.Failed(ApkFiles.friendlyError(it))) }
            }
            _state.update { s -> s.copy(running = false, items = s.items.sortedForDisplay()) }
        }
    }

    /** Kuran uygulama (yalnızca bilgi ve öneri dili için; puanı etkilemez). */
    fun installerOf(pkg: String): String? = runCatching {
        val pm = app.packageManager
        if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
        else @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
    }.getOrNull()

    /** Ekrandan çıkarken: tarama sürüyorsa listeye dokunma (arka planda devam eder); bitmişse kapat. */
    fun leave() { if (!_state.value.running) close() }

    private fun List<BatchItem>.sortedForDisplay() = sortedWith(
        compareByDescending<BatchItem> { (it.status as? ItemStatus.Done)?.score ?: -1 }.thenBy { it.title.lowercase() },
    )

    private fun setStatus(id: String, st: ItemStatus) =
        _state.update { s -> s.copy(items = s.items.map { if (it.id == id) it.copy(status = st) else it }) }

    private fun load(kind: BatchKind, title: String, lister: suspend () -> List<BatchItem>) {
        job?.cancel()
        reports.clear()
        _state.update { it.copy(kind = kind, title = title, items = emptyList(), loading = true, running = false, message = null) }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { lister() } }
            _state.update {
                it.copy(
                    loading = false,
                    items = r.getOrDefault(emptyList()),
                    message = r.exceptionOrNull()?.let { e -> t("Liste okunamadı: ${e.message}", "Couldn't read the list: ${e.message}") }
                        ?: if (r.getOrNull().isNullOrEmpty()) t("Burada APK bulunamadı.", "No APKs found here.") else null,
                )
            }
        }
    }

    private fun listFolder(tree: Uri): List<BatchItem> {
        val cr = getApplication<Application>().contentResolver
        val out = mutableListOf<BatchItem>()
        // Alt klasörlere de bir seviye in (ör. İndirilenler/Telegram). Derinlik sınırlı: performans ve gizlilik.
        fun walk(docId: String, depth: Int, path: String) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            cr.query(children, arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE,
            ), null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0); val name = c.getString(1) ?: continue; val mime = c.getString(2)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth < 2) walk(id, depth + 1, "$path$name/")
                    } else if (name.endsWith(".apk", true) || mime == APK_MIME || BUNDLE_EXT.any { name.endsWith(it, true) }) {
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                        val size = if (c.isNull(3)) null else c.getLong(3)
                        out += BatchItem(uri.toString(), name, path + (size?.let { " · ${it / 1024 / 1024} MB" } ?: ""), ItemSource.Document(uri))
                    }
                }
            }
        }
        walk(DocumentsContract.getTreeDocumentId(tree), 0, "")
        return out.sortedBy { it.title.lowercase() }
    }

    private fun listInstalled(includeSystem: Boolean): List<BatchItem> {
        val pm = getApplication<Application>().packageManager
        val own = getApplication<Application>().packageName
        @Suppress("DEPRECATION")
        val apps = if (android.os.Build.VERSION.SDK_INT >= 33) pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        else pm.getInstalledApplications(0)
        return apps.asSequence()
            .filter { it.packageName != own }
            .filter { includeSystem || (it.flags and ApplicationInfo.FLAG_SYSTEM == 0) || (it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0) }
            .filter { File(it.sourceDir ?: "").canRead() }
            .map { ai ->
                val label = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(ai.packageName)
                val splits = ai.splitSourceDirs?.size ?: 0
                BatchItem(
                    id = "pkg:" + ai.packageName,
                    title = label,
                    subtitle = ai.packageName + if (splits > 0) t(" · +$splits parça", " · +$splits parts") else "",
                    source = ItemSource.Installed(ai.packageName, ai.sourceDir, ai.splitSourceDirs.orEmpty().toList()),
                    status = restoredStatus(ai.packageName) ?: ItemStatus.Waiting,
                )
            }
            .sortedBy { it.title.lowercase() }
            .toList()
    }

    /** Aynı kural sürümüyle ve uygulama güncellenmeden önce yapılmış tarama varsa onu "tarandı" olarak getir (kaldığı yerden sürme). */
    private fun restoredStatus(pkg: String): ItemStatus.Done? {
        val last = HistoryStore.scans(app, pkg).maxByOrNull { it.scannedAt } ?: return null
        val current = RuleSets.get(app).version
        val updated = HistoryStore.installedUpdateTime(app, pkg)
        if (!last.fromInstalled || last.rulesVersion != current || last.installedUpdateTime == null || last.installedUpdateTime != updated) return null
        return ItemStatus.Done(last.score, last.level.label, last.level.ordinal, last.findings.size, last.trackers.size, restored = true)
    }

    private fun displayName(uri: Uri): String? = ApkFiles.displayName(getApplication(), uri)

}
