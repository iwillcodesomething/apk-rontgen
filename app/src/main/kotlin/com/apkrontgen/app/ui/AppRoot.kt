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
import com.apkrontgen.app.analysis.BatchViewModel

enum class Screen { Home, Batch, Licenses, About }

/** APK olarak açılabilecek MIME türleri (bazı dosya yöneticileri APK'yi genel ikili dosya olarak bildirir). */
private val APK_MIME_TYPES = arrayOf(
    "application/vnd.android.package-archive",
    "application/octet-stream",
    "application/zip",
)

/** Basit, kütüphanesiz gezinme. */
@Composable
fun AppRoot(vm: AnalysisViewModel = viewModel(), batch: BatchViewModel = viewModel()) {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    val state by vm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.analyze(uri)
    }
    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) { batch.openFiles(uris); screen = Screen.Batch }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) { batch.openFolder(tree); screen = Screen.Batch }
    }

    val done = state as? AnalysisState.Done
    if (done != null) {
        BackHandler { vm.reset() }
        ReportScreen(done.report, onBack = vm::reset, onPickAnother = { vm.reset(); picker.launch(APK_MIME_TYPES) })
        return
    }

    BackHandler(enabled = screen != Screen.Home) {
        if (screen == Screen.Batch) batch.close()
        screen = Screen.Home
    }
    when (screen) {
        Screen.Home -> HomeScreen(
            state = state,
            onPick = { picker.launch(APK_MIME_TYPES) },
            onPickMany = { multiPicker.launch(APK_MIME_TYPES) },
            onFolder = {
                val saved = batch.savedFolder()
                if (saved != null) { batch.openFolder(saved); screen = Screen.Batch } else folderPicker.launch(null)
            },
            onInstalled = { batch.openInstalled(); screen = Screen.Batch },
            onDismissError = vm::reset,
            onLicenses = { screen = Screen.Licenses },
            onAbout = { screen = Screen.About },
        )
        Screen.Batch -> BatchScreen(
            vm = batch,
            onOpenReport = { vm.show(it) },
            onChangeFolder = { folderPicker.launch(null) },
            onBack = { batch.close(); screen = Screen.Home },
        )
        Screen.Licenses -> LicensesScreen(onBack = { screen = Screen.Home })
        Screen.About -> AboutScreen(onBack = { screen = Screen.Home })
    }
}
