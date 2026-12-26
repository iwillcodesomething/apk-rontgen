package com.apkrontgen.app.analysis

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.ReportBuilder
import com.apkrontgen.rules.VersionDiff
import com.apkrontgen.app.history.HistoryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.apkrontgen.core.i18n.t

sealed interface AnalysisState {
    data object Idle : AnalysisState
    data class Running(val step: String) : AnalysisState
    /** [source]: yalıtılmış alana göndermek için asıl dosyanın adresi (kurulu uygulamalarda yok). */
    data class Done(val report: Report, val source: Uri? = null, val diff: VersionDiff? = null) : AnalysisState
    data class Failed(val message: String) : AnalysisState
}

/**
 * Tek bir APK'yi (dosya seçici, Paylaş menüsü veya "Birlikte aç") cihaz içinde analiz eder.
 * Hiçbir veri cihaz dışına çıkmaz (uygulamanın internet izni yok).
 */
class AnalysisViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<AnalysisState>(AnalysisState.Idle)
    val state: StateFlow<AnalysisState> = _state.asStateFlow()

    init {
        ApkFiles.cleanCache(app)
    }

    fun analyze(uri: Uri) {
        if (_state.value is AnalysisState.Running) return
        viewModelScope.launch {
            _state.value = AnalysisState.Running(t("Dosya hazırlanıyor…", "Preparing the file…"))
            val ctx = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = ApkFiles.displayName(ctx, uri) ?: "secilen.apk"
                    val report = ApkFiles.withCopy(ctx, uri) { file ->
                        val facts = ApkAnalyzer.analyze(file, name).facts
                        ReportBuilder.build(facts, RuleSets.get(ctx))
                    }
                    // V8: aynı paketin önceki taramasıyla fark, sonra geçmişe kayıt (yalnızca cihazda).
                    val diff = HistoryStore.diffWithPrevious(ctx, report)
                    HistoryStore.record(ctx, report)
                    report to diff
                }
            }
            _state.value = result.fold(
                onSuccess = { (r, d) -> AnalysisState.Done(r, uri, d) },
                onFailure = { AnalysisState.Failed(ApkFiles.friendlyError(it)) },
            )
        }
    }

    /** V17: bildirimden açılan "geçmişi göster" isteği (birden fazla uygulama tarandıysa). */
    enum class Nav { HISTORY, GUARD }
    private val _nav = MutableStateFlow<Nav?>(null)
    /** V17/V20: bildirimden gelen ekran isteği (geçmiş veya koruma). */
    val navRequest: StateFlow<Nav?> = _nav.asStateFlow()
    fun requestHistory() { _nav.value = Nav.HISTORY }
    fun requestGuard() { _nav.value = Nav.GUARD }
    fun navHandled() { _nav.value = null }

    /** V17: kurulu bir uygulamayı inceler (otomatik tarama bildiriminden). */
    fun analyzeInstalled(pkg: String) {
        if (_state.value is AnalysisState.Running) return
        viewModelScope.launch {
            _state.value = AnalysisState.Running(t("Uygulama inceleniyor…", "Checking the app…"))
            val ctx = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val pm = ctx.packageManager
                    val ai = pm.getApplicationInfo(pkg, 0)
                    val name = pm.getApplicationLabel(ai).toString()
                    val facts = ApkAnalyzer.analyze(java.io.File(ai.sourceDir), name, ai.splitSourceDirs.orEmpty().map { java.io.File(it) }).facts
                    val installer = runCatching {
                        if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
                        else @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
                    }.getOrNull()
                    val report = ReportBuilder.build(facts, RuleSets.get(ctx), com.apkrontgen.rules.ScanContext(true, installer))
                    val diff = HistoryStore.diffWithPrevious(ctx, report)
                    HistoryStore.record(ctx, report, fromInstalled = true)
                    report to diff
                }
            }
            _state.value = result.fold(
                onSuccess = { (r, d) -> AnalysisState.Done(r, null, d?.takeIf { it.hasChanges }) },
                onFailure = { AnalysisState.Failed(ApkFiles.friendlyError(it)) },
            )
        }
    }

    /** Toplu taramadan açılan hazır rapor. */
    fun show(report: Report, source: Uri? = null) {
        _state.value = AnalysisState.Done(report, source, HistoryStore.diffWithPrevious(getApplication(), report)?.takeIf { it.hasChanges })
    }

    /** Raporu gösterilen APK'yi yalıtılmış alana aktarır. Sonuç mesajı döner. */
    fun sendToIsolation(denyPermissions: List<String>, noInternet: Boolean, onResult: (String) -> Unit) {
        val done = _state.value as? AnalysisState.Done ?: return
        val uri = done.source ?: return onResult(t("Bu kaynak yalıtılmış alana gönderilemez.", "This source can't be sent to the isolated space."))
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    ApkFiles.withCopy(ctx, uri) { f ->
                        com.apkrontgen.app.isolation.Isolation.sendApkToProfile(
                            ctx, f, done.report.facts.source.fileName ?: "uygulama.apk",
                            done.report.facts.manifest.packageName, denyPermissions, noInternet,
                        )
                    }
                }
            }
            onResult(
                when {
                    r.isFailure -> ApkFiles.friendlyError(r.exceptionOrNull()!!)
                    r.getOrNull() == true -> t("APK yalıtılmış alana aktarıldı; açılan ekrandaki adımları izleyin.", "The APK was sent to the isolated space; follow the steps on the screen that opens.")
                    else -> t("Yalıtılmış alan bulunamadı. Önce ana ekrandan yalıtılmış alanı kurun.", "Isolated space not found. Set it up from the home screen first.")
                },
            )
        }
    }

    fun reset() {
        _state.value = AnalysisState.Idle
    }
}
