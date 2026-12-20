package com.apkrontgen.app.analysis

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.ReportBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AnalysisState {
    data object Idle : AnalysisState
    data class Running(val step: String) : AnalysisState
    data class Done(val report: Report) : AnalysisState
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
            _state.value = AnalysisState.Running("Dosya hazırlanıyor…")
            val ctx = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = ApkFiles.displayName(ctx, uri) ?: "secilen.apk"
                    ApkFiles.withCopy(ctx, uri) { file ->
                        val facts = ApkAnalyzer.analyze(file, name).facts
                        ReportBuilder.build(facts, RuleSets.get(ctx))
                    }
                }
            }
            _state.value = result.fold(
                onSuccess = { AnalysisState.Done(it) },
                onFailure = { AnalysisState.Failed(ApkFiles.friendlyError(it)) },
            )
        }
    }

    /** Toplu taramadan açılan hazır rapor. */
    fun show(report: Report) {
        _state.value = AnalysisState.Done(report)
    }

    fun reset() {
        _state.value = AnalysisState.Idle
    }
}
