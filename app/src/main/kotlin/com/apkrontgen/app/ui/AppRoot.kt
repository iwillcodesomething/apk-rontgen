package com.apkrontgen.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apkrontgen.app.analysis.AnalysisState
import com.apkrontgen.app.analysis.AnalysisViewModel

enum class Screen { Home, Licenses, About }

/** APK olarak açılabilecek MIME türleri (bazı dosya yöneticileri APK'yi genel ikili dosya olarak bildirir). */
private val APK_MIME_TYPES = arrayOf(
    "application/vnd.android.package-archive",
    "application/octet-stream",
    "application/zip",
)

/** Basit, kütüphanesiz gezinme. Ekran sayısı artınca Navigation Compose'a geçilebilir. */
@Composable
fun AppRoot(vm: AnalysisViewModel = viewModel()) {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    val state by vm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.analyze(uri)
    }

    val done = state as? AnalysisState.Done
    if (done != null) {
        BackHandler { vm.reset() }
        ReportScreen(done.report, onBack = vm::reset, onPickAnother = { vm.reset(); picker.launch(APK_MIME_TYPES) })
        return
    }

    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }
    when (screen) {
        Screen.Home -> HomeScreen(
            state = state,
            onPick = { picker.launch(APK_MIME_TYPES) },
            onDismissError = vm::reset,
            onLicenses = { screen = Screen.Licenses },
            onAbout = { screen = Screen.About },
        )
        Screen.Licenses -> LicensesScreen(onBack = { screen = Screen.Home })
        Screen.About -> AboutScreen(onBack = { screen = Screen.Home })
    }
}
