package com.apkrontgen.app.analysis

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.ReportBuilder
import com.apkrontgen.rules.RuleSet
import com.apkrontgen.rules.RuleSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipException

sealed interface AnalysisState {
    data object Idle : AnalysisState
    data class Running(val step: String) : AnalysisState
    data class Done(val report: Report) : AnalysisState
    data class Failed(val message: String) : AnalysisState
}

/**
 * Seçilen APK'yi uygulamanın önbelleğine kopyalar, cihaz içinde analiz eder ve kopyayı siler.
 * Hiçbir veri cihaz dışına çıkmaz (uygulamanın internet izni yok).
 */
class AnalysisViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<AnalysisState>(AnalysisState.Idle)
    val state: StateFlow<AnalysisState> = _state.asStateFlow()

    private val ruleSet: RuleSet by lazy {
        val assets = app.assets
        RuleSet.load(RuleSource { name -> assets.open("rules/$name").bufferedReader().use { it.readText() } })
    }

    fun analyze(uri: Uri) {
        if (_state.value is AnalysisState.Running) return
        viewModelScope.launch {
            _state.value = AnalysisState.Running("Dosya hazırlanıyor…")
            val result = withContext(Dispatchers.IO) { runCatching { doAnalyze(uri) } }
            _state.value = result.fold(
                onSuccess = { AnalysisState.Done(it) },
                onFailure = { AnalysisState.Failed(friendlyError(it)) },
            )
        }
    }

    fun reset() {
        _state.value = AnalysisState.Idle
    }

    private suspend fun doAnalyze(uri: Uri): Report {
        val ctx = getApplication<Application>()
        val name = displayName(uri) ?: "secilen.apk"
        val dir = File(ctx.cacheDir, "tarama").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // önceki yarım kalmış kopyalar
        val tmp = File.createTempFile("apk", ".apk", dir)
        try {
            ctx.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Dosya açılamadı" }
                tmp.outputStream().use { out ->
                    val buf = ByteArray(256 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) throw TooLargeException()
                        out.write(buf, 0, n)
                    }
                }
            }
            withContext(Dispatchers.Main) { _state.value = AnalysisState.Running("İnceleniyor…") }
            val facts = ApkAnalyzer.analyze(tmp, name).facts
            return ReportBuilder.build(facts, ruleSet)
        } finally {
            tmp.delete()
        }
    }

    private fun displayName(uri: Uri): String? = runCatching {
        getApplication<Application>().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun friendlyError(t: Throwable): String = when (t) {
        is TooLargeException -> "Dosya çok büyük (1,5 GB üstü). Bu sürüm bu boyuttaki dosyaları incelemiyor."
        is ZipException -> "Bu dosya geçerli bir APK değil veya bozuk (ZIP olarak açılamadı)."
        is SecurityException -> "Dosyaya erişim izni alınamadı. Dosyayı yeniden seçin."
        else -> "Dosya incelenemedi: ${t.message ?: t.javaClass.simpleName}"
    }

    private class TooLargeException : RuntimeException()

    companion object {
        private const val MAX_BYTES = 1536L * 1024 * 1024
    }
}
