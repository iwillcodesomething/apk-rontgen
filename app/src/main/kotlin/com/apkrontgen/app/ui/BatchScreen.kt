package com.apkrontgen.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apkrontgen.app.analysis.BatchItem
import com.apkrontgen.app.analysis.BatchKind
import com.apkrontgen.app.analysis.BatchViewModel
import com.apkrontgen.app.analysis.ItemStatus
import com.apkrontgen.rules.Report
import com.apkrontgen.core.i18n.t

@Composable
fun BatchScreen(vm: BatchViewModel, onOpenReport: (Report, android.net.Uri?) -> Unit, onChangeFolder: () -> Unit, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val done = s.items.count { it.status is ItemStatus.Done }
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    // V12: ilerleme bildirimi için Android 13+ bildirim izni. Reddedilse de tarama arka planda sürer.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val notifyPerm = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    val askNotify = {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) notifyPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(topBar = { BackTopBar(s.title, onBack) }) { pad ->
      Row(Modifier.padding(pad).fillMaxSize()) {
        LazyColumn(
            (if (wide) Modifier.weight(0.42f) else Modifier.fillMaxWidth()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    if (s.kind == BatchKind.INSTALLED) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = s.includeSystemApps, enabled = !s.running, onCheckedChange = { vm.openInstalled(it) })
                            Text(t("Sistem uygulamalarını da göster", "Also show system apps"), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (s.kind == BatchKind.FOLDER) {
                        OutlinedButton(onClick = onChangeFolder, enabled = !s.running) { Text(t("Başka klasör seç", "Choose another folder")) }
                        Text(
                            t("Not: Android 11 ve sonrasında \"İndirilenler\" klasörünün kendisi seçilemez; içindeki bir alt klasörü " +
                                "seçin veya ana ekrandaki \"Birden çok APK seç\" ile İndirilenler'den dosya seçin.", "Note: On Android 11 and later the \"Downloads\" folder itself can't be chosen; pick a subfolder inside it, or use \"Choose several APKs\" on the home screen to pick files from Downloads."),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (s.loading) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Text(t("Liste hazırlanıyor…", "Preparing the list…"))
                    }
                    s.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    if (s.items.isNotEmpty()) {
                        Text(t("${s.items.size} öğe · $done tarandı", "${s.items.size} items · $done scanned"), style = MaterialTheme.typography.bodyMedium)
                        if (s.running) {
                            LinearProgressIndicator(progress = { done / s.items.size.toFloat() }, modifier = Modifier.fillMaxWidth())
                            Text(
                                t("Tarama arka planda sürer: bu ekrandan veya uygulamadan çıkabilirsiniz. İlerlemeyi bildirimden izleyebilirsiniz.",
                                    "The scan continues in the background: you can leave this screen or the app. Follow progress in the notification."),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            OutlinedButton(onClick = vm::stop) { Text(t("Durdur", "Stop")) }
                        } else if (done < s.items.size) {
                            Button(onClick = { askNotify(); vm.scan() }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (done == 0) t("Hepsini tara", "Scan all") else t("Kalanları tara", "Scan the rest"))
                            }
                        }
                        // V10: yanlış alarm ölçümüne katkı (yalnızca kullanıcı paylaşırsa telefondan çıkar).
                        if (!s.running && done > 0 && s.kind == BatchKind.INSTALLED) {
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            // V32: önceki oturumdan geri yüklenen öğelerin raporu bellekte yok; dosyaya sessizce eksik girmesinler,
                            // önce yeniden taranırlar.
                            val restored = s.items.filter { (it.status as? ItemStatus.Done)?.restored == true }.map { it.id }
                            OutlinedButton(onClick = {
                                if (restored.isNotEmpty()) vm.scan(restored)
                                else vm.measurementShareIntent()?.let { runCatching { ctx.startActivity(it) } }
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (restored.isEmpty()) t("Ölçüm için dışa aktar", "Export for measurement")
                                else t("Ölçüm için hazırla (${restored.size} uygulama yeniden taranacak)", "Prepare for measurement (${restored.size} apps will be rescanned)"))
                            }
                            Text(
                                t("Taranan uygulamaların adlarını, sürümlerini, izinlerini, bulgularını ve incelemede toplanan teknik olguları (koddaki adresler, kullanılan sistem işlevleri, imza bilgisi) içeren sıkıştırılmış bir dosya hazırlar. Kişisel verileriniz (mesajlar, fotoğraflar, rehber) içinde yoktur. Yalnızca siz paylaşırsanız telefondan çıkar; yanlış alarmları ölçmek için kullanılır.",
                                    "Prepares a compressed file with the scanned apps' names, versions, permissions, findings and the technical facts gathered in the check (addresses in the code, system functions used, signing details). It contains none of your personal data (messages, photos, contacts). It only leaves the phone if you share it; it's used to measure false alarms."),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            items(s.items, key = { it.id }) { item ->
                BatchRow(item, onClick = {
                    when (item.status) {
                        is ItemStatus.Done -> when {
                            // Önceki taramadan geri yüklenen öğenin raporu bellekte yok: yeniden tara.
                            vm.report(item.id) == null -> if (!s.running) vm.scan(listOf(item.id))
                            wide -> selected = item.id
                            else -> vm.report(item.id)?.let { onOpenReport(it, (item.source as? com.apkrontgen.app.analysis.ItemSource.Document)?.uri) }
                        }
                        is ItemStatus.Waiting, is ItemStatus.Failed -> if (!s.running) vm.scan(listOf(item.id))
                        ItemStatus.Running -> Unit
                    }
                })
            }
            item { Spacer(Modifier.padding(16.dp)) }
        }
        if (wide) {
            // Tablet / yatay ekran: liste solda, seçilen rapor sağda.
            val item = s.items.firstOrNull { it.id == selected }
            val report = selected?.let { vm.report(it) }
            Box(Modifier.weight(0.58f).fillMaxSize()) {
                if (report == null || item == null) Text(
                    t("Raporunu görmek için soldan taranmış bir uygulama seçin.", "Pick a scanned app on the left to see its report."),
                    style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(24.dp),
                ) else ReportBody(report, extra = {
                    OutlinedButton(onClick = { onOpenReport(report, (item.source as? com.apkrontgen.app.analysis.ItemSource.Document)?.uri) },
                        modifier = Modifier.padding(top = 8.dp)) { Text(t("Tam ekranda aç (yalıtma ve temiz kopya)", "Open full screen (isolation and cleaned copy)")) }
                })
            }
        }
      }
    }
}

@Composable
private fun BatchRow(item: BatchItem, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall)
                Text(item.subtitle, style = MaterialTheme.typography.bodySmall)
                when (val st = item.status) {
                    is ItemStatus.Done -> {
                        Text(t("${st.findings} bulgu · ${st.trackers} takipçi · raporu aç", "${st.findings} findings · ${st.trackers} trackers · open report"), style = MaterialTheme.typography.labelSmall)
                        if (st.changes > 0) Text(t("Önceki taramaya göre ${st.changes} önemli değişiklik", "${st.changes} important change(s) since the previous scan"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                    is ItemStatus.Failed -> Text(st.message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    ItemStatus.Waiting -> Text(t("Taramak için dokunun", "Tap to scan"), style = MaterialTheme.typography.labelSmall)
                    ItemStatus.Running -> Text(t("İnceleniyor…", "Checking…"), style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.width(8.dp))
            when (val st = item.status) {
                is ItemStatus.Done -> LevelBadge(st.score, st.levelLabel, st.levelOrdinal)
                ItemStatus.Running -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                else -> Unit
            }
        }
    }
}

@Composable
private fun LevelBadge(score: Int, label: String, ordinal: Int) {
    val c = when (ordinal) { 3 -> Color(0xFFB3261E); 2 -> Color(0xFFD9480F); 1 -> Color(0xFFB7791F); else -> Color(0xFF2F6F4E) }
    Surface(color = c.copy(alpha = 0.15f), shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score", color = c, style = MaterialTheme.typography.titleMedium)
            Text(label, color = c, style = MaterialTheme.typography.labelSmall)
        }
    }
}
