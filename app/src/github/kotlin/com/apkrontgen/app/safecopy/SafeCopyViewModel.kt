package com.apkrontgen.app.safecopy

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apkrontgen.app.analysis.ApkFiles
import com.apkrontgen.app.analysis.RuleSets
import com.apkrontgen.app.isolation.Isolation
import com.apkrontgen.app.isolation.PermissionPolicy
import com.apkrontgen.app.isolation.ReceiveApkActivity
import com.apkrontgen.cleaner.ApkCleaner
import com.apkrontgen.cleaner.CleanException
import com.apkrontgen.cleaner.CleanOption
import com.apkrontgen.cleaner.CleanPlanner
import com.apkrontgen.cleaner.CleanRescan
import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.RiskLevel
import com.apkrontgen.rules.ReportBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.apkrontgen.core.i18n.t

sealed interface SafeCopyState {
    data object Choosing : SafeCopyState
    data class Working(val step: String) : SafeCopyState
    data class Ready(val file: File, val name: String, val changes: List<String>, val before: Report, val after: Report) : SafeCopyState
    data class Failed(val message: String) : SafeCopyState
}

/** Temizlenmiş kopya: seçenekler → kopya → yeniden tarama → önce/sonra. Hepsi cihaz içinde. */
class SafeCopyViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<SafeCopyState>(SafeCopyState.Choosing)
    val state: StateFlow<SafeCopyState> = _state.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun options(report: Report): List<CleanOption> =
        CleanPlanner.plan(report, RuleSets.get(getApplication()).trackerList)

    fun build(report: Report, source: Uri, selected: List<CleanOption>) {
        if (_state.value is SafeCopyState.Working) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _state.value = SafeCopyState.Working(t("Kopya hazırlanıyor…", "Preparing the copy…"))
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(ctx.filesDir, "temiz-kopya").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                    val base = (report.facts.manifest.label ?: report.facts.manifest.packageName).replace(Regex("[^A-Za-z0-9._-]"), "_")
                    val name = "$base-temiz.apk"
                    val result = ApkFiles.withCopy(ctx, source) { file -> ApkCleaner.clean(file, selected, LocalSigner.key(), dir, name) }
                    val after = CleanRescan.report(result, name, RuleSets.get(ctx))
                    SafeCopyState.Ready(result.output, name, result.changes, report, after)
                }
            }
            _state.value = r.getOrElse { e ->
                SafeCopyState.Failed(if (e is CleanException) e.message ?: t("Kopya üretilemedi.", "Couldn't make the copy.") else ApkFiles.friendlyError(e))
            }
        }
    }

    /** Önerilen: temizlenmiş kopyayı da yalıtılmış alana kur; kalan engellenebilir izinler orada da engellenir. */
    fun sendToIsolation() {
        val ready = _state.value as? SafeCopyState.Ready ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    Isolation.sendApkToProfile(
                        ctx, ready.file, ready.name, ready.after.facts.manifest.packageName,
                        PermissionPolicy.suggestions(ready.after).keys.toList(),
                        noInternet = ready.before.level == RiskLevel.HIGH || ready.before.level == RiskLevel.VERY_HIGH,
                    )
                }.getOrDefault(false)
            }
            _message.value = if (ok) t("Kopya yalıtılmış alana aktarıldı; açılan ekrandaki adımları izleyin.", "The copy was sent to the isolated space; follow the steps on the screen that opens.") +
                (if (ready.before.level == RiskLevel.HIGH || ready.before.level == RiskLevel.VERY_HIGH) t(" Orada internetsiz çalışacak.", " It will run without internet there.") else "")
            else t("Yalıtılmış alan bulunamadı. Önce ana ekrandan yalıtılmış alanı kurun.", "Isolated space not found. Set it up from the home screen first.")
        }
    }

    fun saveToDownloads() {
        val ready = _state.value as? SafeCopyState.Ready ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ReceiveApkActivity.saveToDownloads(ctx, Uri.fromFile(ready.file), ready.name) } }
            _message.value = r.fold({ t("\"$it\" İndirilenler/APK Röntgen klasörüne kaydedildi.", "\"$it\" was saved to the Downloads/APK Röntgen folder.") }, { t("Kaydedilemedi: ${it.message}", "Couldn't save: ${it.message}") })
        }
    }

    fun reset() {
        _state.value = SafeCopyState.Choosing
        _message.value = null
    }
}
