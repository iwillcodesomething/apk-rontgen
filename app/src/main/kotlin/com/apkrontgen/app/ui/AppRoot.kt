package com.apkrontgen.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apkrontgen.app.analysis.AnalysisState
import com.apkrontgen.app.analysis.AnalysisViewModel
import com.apkrontgen.app.analysis.BatchViewModel
import com.apkrontgen.app.flavor.Flavor
import com.apkrontgen.core.i18n.t

enum class Screen { Home, Batch, Isolation, History, Licenses, About, Guard }

/** APK olarak açılabilecek MIME türleri (bazı dosya yöneticileri APK'yi genel ikili dosya olarak bildirir). */
private val APK_MIME_TYPES = arrayOf(
    "application/vnd.android.package-archive",
    "application/octet-stream",
    "application/zip",
    // V24: bölünmüş APK paketleri (APKS, XAPK, APKM)
    "application/x-zip-compressed",
    "application/vnd.apkm",
    "application/xapk-package-archive",
)

/** Basit, kütüphanesiz gezinme. */
@Composable
fun AppRoot(vm: AnalysisViewModel = viewModel(), batch: BatchViewModel = BatchViewModel.get(androidx.compose.ui.platform.LocalContext.current)) {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    val state by vm.state.collectAsStateWithLifecycle()
    val batchState by batch.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.analyze(uri)
    }
    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) { batch.openFiles(uris); screen = Screen.Batch }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) { batch.openFolder(tree); screen = Screen.Batch }
    }

    var isolateMessage by remember { mutableStateOf<String?>(null) }
    var guardMessage by remember { mutableStateOf<String?>(null) }
    var guardPkg by rememberSaveable { mutableStateOf<String?>(null) }
    // V17: otomatik tarama bildiriminden "geçmişi göster".
    val navReq by vm.navRequest.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(navReq) {
        when (navReq) {
            com.apkrontgen.app.analysis.AnalysisViewModel.Nav.HISTORY -> { vm.reset(); screen = Screen.History }
            com.apkrontgen.app.analysis.AnalysisViewModel.Nav.GUARD -> if (Flavor.GUARD_AVAILABLE) { vm.reset(); guardPkg = null; screen = Screen.Guard }
            null -> return@LaunchedEffect
        }
        vm.navHandled()
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var safeCopy by rememberSaveable { mutableStateOf(false) }
    val done = state as? AnalysisState.Done
    if (done != null) {
        val source = done.source
        if (safeCopy && source != null && Flavor.SAFE_COPY_AVAILABLE) {
            BackHandler { safeCopy = false }
            Flavor.SafeCopyScreen(done.report, source, onBack = { safeCopy = false })
            return
        }
        BackHandler { isolateMessage = null; vm.reset() }
        ReportScreen(
            done.report,
            onBack = { isolateMessage = null; vm.reset() },
            onPickAnother = { isolateMessage = null; vm.reset(); picker.launch(APK_MIME_TYPES) },
            onIsolate = if (source != null) ({ deny, noNet -> vm.sendToIsolation(deny, noNet) { isolateMessage = it } }) else null,
            isolateMessage = isolateMessage,
            onSafeCopy = if (source != null && Flavor.SAFE_COPY_AVAILABLE) ({ safeCopy = true }) else null,
            showSafeCopy = source != null,
            diff = done.diff,
            onGuard = if (Flavor.GUARD_AVAILABLE) ({
                val pkg = done.report.facts.manifest.packageName
                if (source == null || done.report.context.installed) {
                    guardPkg = pkg; guardMessage = null; vm.reset(); screen = Screen.Guard
                } else {
                    val settings = runCatching { Flavor.installAndGuard(ctx, source, pkg, done.report.facts.manifest.label ?: pkg) }
                        .onFailure { guardMessage = t("Kurulum başlatılamadı: ${it.message}", "Couldn't start the install: ${it.message}") }.getOrNull()
                    if (settings != null) {
                        guardMessage = t("Önce APK Röntgen'e \"Bilinmeyen uygulamaları yükle\" izni verin, sonra tekrar \"Kur ve koru\"ya dokunun.",
                            "First allow APK Röntgen to \"Install unknown apps\", then tap \"Install and protect\" again.")
                        runCatching { ctx.startActivity(settings) }
                    } else if (guardMessage == null) {
                        guardMessage = t("Android'in kurulum onayı açılacak. Kurulum bitince koruma ilk açılıştan önce uygulanır.",
                            "Android's install confirmation will open. When it finishes, protection is applied before first launch.")
                    }
                }
            }) else null,
            guardMessage = guardMessage,
        )
        return
    }
    safeCopy = false

    BackHandler(enabled = screen != Screen.Home) {
        if (screen == Screen.Batch) batch.leave()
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
            onIsolation = { screen = Screen.Isolation },
            onHistory = { screen = Screen.History },
            onDismissError = vm::reset,
            onLicenses = { screen = Screen.Licenses },
            onAbout = { screen = Screen.About },
            onGuard = if (Flavor.GUARD_AVAILABLE) ({ guardPkg = null; screen = Screen.Guard }) else null,
            batchProgress = batchState.takeIf { it.running }?.let { b -> b.items.count { it.status is com.apkrontgen.app.analysis.ItemStatus.Done } to b.items.size },
            onOpenBatch = { screen = Screen.Batch },
        )
        Screen.Batch -> BatchScreen(
            vm = batch,
            onOpenReport = { report, source -> vm.show(report, source) },
            onChangeFolder = { folderPicker.launch(null) },
            onBack = { batch.leave(); screen = Screen.Home },
        )
        Screen.Isolation -> IsolationScreen(onBack = { screen = Screen.Home })
        Screen.History -> HistoryScreen(
            onBack = { screen = Screen.Home },
            onScanUpdated = { pkgs -> batch.openUpdated(pkgs); screen = Screen.Batch },
        )
        Screen.Licenses -> LicensesScreen(onBack = { screen = Screen.Home })
        Screen.Guard -> Flavor.GuardScreen(guardPkg, onBack = { screen = Screen.Home })
        Screen.About -> AboutScreen(onBack = { screen = Screen.Home })
    }
}
