package com.apkrontgen.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.dp
import com.apkrontgen.app.BuildConfig
import com.apkrontgen.app.analysis.AnalysisState
import com.apkrontgen.core.i18n.t

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: AnalysisState,
    onPick: () -> Unit,
    onPickMany: () -> Unit,
    onFolder: () -> Unit,
    onInstalled: () -> Unit,
    onIsolation: () -> Unit,
    onHistory: () -> Unit = {},
    onDismissError: () -> Unit,
    onLicenses: () -> Unit,
    onAbout: () -> Unit,
    /** V12: arka planda süren toplu tarama (tarandı, toplam). */
    batchProgress: Pair<Int, Int>? = null,
    onOpenBatch: () -> Unit = {},
    /** V13: ana telefonda koruma (yalnızca GitHub sürümü). */
    onGuard: (() -> Unit)? = null,
) {
    val running = state as? AnalysisState.Running
    Scaffold(topBar = { TopAppBar(title = { Text("APK Röntgen") }) }) { pad ->
      // Tablet ve yatay ekranda içerik okunaklı genişlikte ortalanır.
      Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                t("Bir APK'yi kurmadan önce telefonun içinde inceleyin.", "Check an APK on your phone before you install it."),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                t("Analiz tamamen cihazınızda yapılır. Uygulamanın internet izni yoktur; " +
                    "hiçbir dosya veya bilgi dışarı gönderilmez.", "The analysis runs entirely on your device. The app has no internet permission; no file or data is sent anywhere."),
                style = MaterialTheme.typography.bodyMedium,
            )
            batchProgress?.let { (done, total) ->
                OutlinedButton(onClick = onOpenBatch, modifier = Modifier.fillMaxWidth()) {
                    Text(t("Tarama sürüyor: $done/$total · göster", "Scan in progress: $done/$total · show"))
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = onPick, enabled = running == null, modifier = Modifier.fillMaxWidth()) {
                Text(t("APK dosyası seç ve incele", "Choose an APK file and check it"))
            }
            if (running != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Text(running.step, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(t("Toplu tarama", "Batch scan"), style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = onPickMany, enabled = running == null, modifier = Modifier.fillMaxWidth()) {
                Text(t("Birden çok APK seç (ör. İndirilenler)", "Choose several APKs (e.g. Downloads)"))
            }
            OutlinedButton(onClick = onFolder, enabled = running == null, modifier = Modifier.fillMaxWidth()) {
                Text(t("Bir klasördeki APK'leri tara", "Scan the APKs in a folder"))
            }
            OutlinedButton(onClick = onInstalled, enabled = running == null, modifier = Modifier.fillMaxWidth()) {
                Text(t("Kurulu uygulamaları tara", "Scan installed apps"))
            }
            Text(t("Geçmiş", "History"), style = MaterialTheme.typography.titleSmall)
            // V8: son taramadan sonra güncellenen kurulu uygulamalar (açılışta kontrol edilir).
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val updated = androidx.compose.runtime.remember { com.apkrontgen.app.history.HistoryStore.updatedSinceLastScan(ctx).size }
            if (updated > 0) Text(
                t("$updated uygulama son taramadan sonra güncellendi. Geçmiş ekranından yeni sürümleri tarayıp farkı görebilirsiniz.", "$updated app(s) updated since the last scan. Scan the new versions from the History screen to see what changed."),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            )
            OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) {
                Text(if (updated > 0) t("Tarama geçmişi ($updated güncelleme)", "Scan history ($updated updates)") else t("Tarama geçmişi ve sürüm farkları", "Scan history and version changes"))
            }
            Text(t("Koruma", "Protection"), style = MaterialTheme.typography.titleSmall)
            onGuard?.let { g ->
                Button(onClick = g, modifier = Modifier.fillMaxWidth()) {
                    Text(t("Ana telefonda koruma (ikinci profil yok)", "Protection on the main phone (no second profile)"))
                }
            }
            OutlinedButton(onClick = onIsolation, modifier = Modifier.fillMaxWidth()) {
                Text(if (onGuard != null) t("İş profili alanı (isteğe bağlı)", "Work profile space (optional)") else t("APK Röntgen alanı (yalıtılmış alan)", "APK Röntgen space (isolated space)"))
            }
            Text(
                t("İpucu: Dosya yöneticisinde veya tarayıcıda bir APK'ye uzun basıp Paylaş > \"APK Röntgen ile incele\" diyebilirsiniz.", "Tip: In a file manager or browser, long-press an APK and choose Share > \"Check with APK Röntgen\"."),
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = onAbout, modifier = Modifier.fillMaxWidth()) { Text(t("Hakkında ve gizlilik", "About and privacy")) }
            OutlinedButton(onClick = onLicenses, modifier = Modifier.fillMaxWidth()) { Text(t("Lisanslar", "Licenses")) }
            Spacer(Modifier.height(16.dp))
            Text(t("Sürüm ${BuildConfig.VERSION_NAME}", "Version ${BuildConfig.VERSION_NAME}"), style = MaterialTheme.typography.labelSmall)
        }
    }
    if (state is AnalysisState.Failed) {
        AlertDialog(
            onDismissRequest = onDismissError,
            confirmButton = { TextButton(onClick = onDismissError) { Text(t("Tamam", "OK")) } },
            title = { Text(t("İncelenemedi", "Could not check")) },
            text = { Text(state.message) },
        )
    }
    }
}
