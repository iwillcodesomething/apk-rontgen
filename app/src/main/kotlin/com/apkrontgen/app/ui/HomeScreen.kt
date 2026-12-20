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
                "Bir APK'yi kurmadan önce telefonun içinde inceleyin.",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Analiz tamamen cihazınızda yapılır. Uygulamanın internet izni yoktur; " +
                    "hiçbir dosya veya bilgi dışarı gönderilmez.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = onPick, enabled = running == null, modifier = Modifier.fillMaxWidth()) {
                Text("APK dosyası seç ve incele")
            }
            if (running != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Text(running.step, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text("Toplu tarama", style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = onPickMany, enabled = running == null, modifier = Modifier.fillMaxWidth()) {
                Text("Birden çok APK seç (ör. İndirilenler)")
            }
            OutlinedButton(onClick = onFolder, enabled = running == null, modifier = Modifier.fillMaxWidth()) {
                Text("Bir klasördeki APK'leri tara")
            }
            OutlinedButton(onClick = onInstalled, enabled = running == null, modifier = Modifier.fillMaxWidth()) {
                Text("Kurulu uygulamaları tara")
            }
            Text("Geçmiş", style = MaterialTheme.typography.titleSmall)
            // V8: son taramadan sonra güncellenen kurulu uygulamalar (açılışta kontrol edilir).
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val updated = androidx.compose.runtime.remember { com.apkrontgen.app.history.HistoryStore.updatedSinceLastScan(ctx).size }
            if (updated > 0) Text(
                "$updated uygulama son taramadan sonra güncellendi. Geçmiş ekranından yeni sürümleri tarayıp farkı görebilirsiniz.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            )
            OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) {
                Text(if (updated > 0) "Tarama geçmişi ($updated güncelleme)" else "Tarama geçmişi ve sürüm farkları")
            }
            Text("Yalıtım", style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = onIsolation, modifier = Modifier.fillMaxWidth()) {
                Text("APK Röntgen alanı (yalıtılmış alan)")
            }
            Text(
                "İpucu: Dosya yöneticisinde veya tarayıcıda bir APK'ye uzun basıp Paylaş > \"APK Röntgen ile incele\" diyebilirsiniz.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = onAbout, modifier = Modifier.fillMaxWidth()) { Text("Hakkında ve gizlilik") }
            OutlinedButton(onClick = onLicenses, modifier = Modifier.fillMaxWidth()) { Text("Lisanslar") }
            Spacer(Modifier.height(16.dp))
            Text("Sürüm ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelSmall)
        }
    }
    if (state is AnalysisState.Failed) {
        AlertDialog(
            onDismissRequest = onDismissError,
            confirmButton = { TextButton(onClick = onDismissError) { Text("Tamam") } },
            title = { Text("İncelenemedi") },
            text = { Text(state.message) },
        )
    }
    }
}
