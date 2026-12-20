package com.apkrontgen.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.apkrontgen.app.history.HistoryStore
import com.apkrontgen.rules.VersionDiff
import java.text.DateFormat
import java.util.Date
import com.apkrontgen.core.i18n.t

private fun formatTime(t: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(t))

/** V8: önceki taramaya göre değişenler. İmza değişimi her zaman en üstte. */
@Composable
fun DiffCard(diff: VersionDiff, title: String = t("Önceki taramaya göre", "Compared with the previous scan")) {
    val serious = diff.signatureChanged || diff.downgrade || diff.addedPermissions.isNotEmpty() || diff.scoreDelta >= 10
    Card(
        Modifier.fillMaxWidth(),
        colors = if (serious) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer) else CardDefaults.cardColors(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                t("${diff.old.versionName ?: "?"} (${formatTime(diff.old.scannedAt)}) → ${diff.new.versionName ?: "?"} · puan ${diff.old.score} → ${diff.new.score}", "${diff.old.versionName ?: "?"} (${formatTime(diff.old.scannedAt)}) → ${diff.new.versionName ?: "?"} · score ${diff.old.score} → ${diff.new.score}"),
                style = MaterialTheme.typography.bodySmall,
            )
            if (!diff.hasChanges) Text(t("İzinlerde, takipçilerde, adreslerde ve imzada değişiklik yok.", "No changes in permissions, trackers, addresses or signature."), style = MaterialTheme.typography.bodyMedium)
            diff.warnings.forEachIndexed { i, w ->
                Text("• $w", style = MaterialTheme.typography.bodyMedium, fontWeight = if (i == 0 && diff.signatureChanged) FontWeight.Bold else FontWeight.Normal)
            }
            DiffLine(t("Yeni izinler", "New permissions"), diff.addedPermissions.map { it.substringAfterLast('.') })
            DiffLine(t("Kaldırılan izinler", "Removed permissions"), diff.removedPermissions.map { it.substringAfterLast('.') })
            DiffLine(t("Yeni takipçiler", "New trackers"), diff.addedTrackers)
            DiffLine(t("Kaldırılan takipçiler", "Removed trackers"), diff.removedTrackers)
            DiffLine(t("Yeni adresler", "New addresses"), diff.addedHosts)
            DiffLine(t("Kaldırılan adresler", "Removed addresses"), diff.removedHosts)
            DiffLine(t("Yeni bulgular", "New findings"), diff.addedFindings.values)
            DiffLine(t("Kaybolan bulgular", "Findings no longer present"), diff.removedFindings.values)
            if (diff.rulesChanged) Text(
                t("Not: iki tarama arasında APK Röntgen'in kuralları güncellendi (${diff.old.rulesVersion} → ${diff.new.rulesVersion}); bazı bulgu farkları bundan olabilir.", "Note: APK Röntgen's rules were updated between the two scans (${diff.old.rulesVersion} → ${diff.new.rulesVersion}); some finding changes may come from that."),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun DiffLine(label: String, items: Collection<String>) {
    if (items.isEmpty()) return
    Text("$label: " + items.take(12).joinToString() + if (items.size > 12) " (+${items.size - 12})" else "", style = MaterialTheme.typography.bodySmall)
}

/** Tarama geçmişi: paketler → taramalar → iki taramayı karşılaştırma. */
@Composable
fun HistoryScreen(onBack: () -> Unit, onScanUpdated: (Set<String>) -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    var openPkg by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val latest = remember(refresh) { HistoryStore.latestPerPackage(ctx) }
    val updated = remember(refresh) { HistoryStore.updatedSinceLastScan(ctx).map { it.packageName }.toSet() }

    val pkg = openPkg
    if (pkg != null) {
        PackageHistory(pkg, onBack = { openPkg = null; refresh++ })
        return
    }
    Scaffold(topBar = { BackTopBar(t("Tarama geçmişi", "Scan history"), onBack) }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 860.dp).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(
                        t("Geçmiş yalnızca bu telefonda tutulur, yedeklenmez ve hiçbir yere gönderilmez. Her paket için en fazla 20 tarama saklanır.", "History is kept only on this phone, is not backed up and is never sent anywhere. Up to 20 scans are kept per package."),
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (updated.isNotEmpty()) item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(t("${updated.size} uygulama son taramadan sonra güncellendi", "${updated.size} app(s) updated since the last scan"), style = MaterialTheme.typography.titleSmall)
                            Text(t("Yeni sürümleri tarayınca önceki sürüme göre farklar gösterilir.", "When you scan the new versions, the changes from the previous version are shown."), style = MaterialTheme.typography.bodySmall)
                            Button(onClick = { onScanUpdated(updated) }, modifier = Modifier.fillMaxWidth()) { Text(t("Güncellenenleri tara", "Scan updated apps")) }
                        }
                    }
                }
                if (latest.isEmpty()) item { Text(t("Henüz kayıtlı tarama yok.", "No saved scans yet."), style = MaterialTheme.typography.bodyMedium) }
                items(latest, key = { it.packageName }) { s ->
                    Card(Modifier.fillMaxWidth().clickable { openPkg = s.packageName }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(s.label ?: s.packageName, style = MaterialTheme.typography.titleSmall)
                                Text("${s.packageName} · ${s.versionName ?: "?"}", style = MaterialTheme.typography.bodySmall)
                                Text(formatTime(s.scannedAt) + if (s.packageName in updated) t(" · güncellendi", " · updated") else "", style = MaterialTheme.typography.labelSmall)
                            }
                            Text("${s.score}", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                if (latest.isNotEmpty()) item {
                    OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) { Text(t("Tüm geçmişi sil", "Delete all history")) }
                }
            }
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text(t("Tüm tarama geçmişi silinsin mi?", "Delete all scan history?")) },
        text = { Text(t("Kayıtlı tüm tarama özetleri bu telefondan silinir. APK'lere ve kurulu uygulamalara dokunulmaz.", "All saved scan summaries are deleted from this phone. APKs and installed apps are not touched.")) },
        confirmButton = { TextButton(onClick = { HistoryStore.clear(ctx); confirmClear = false; refresh++ }) { Text(t("Sil", "Delete")) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(t("Vazgeç", "Cancel")) } },
    )
}

@Composable
private fun PackageHistory(pkg: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scans = remember(pkg) { HistoryStore.scans(ctx, pkg) }
    val picked = remember(pkg) { mutableStateListOf<Long>().apply { scans.take(2).forEach { add(it.scannedAt) } } }
    Scaffold(topBar = { BackTopBar(scans.firstOrNull()?.label ?: pkg, onBack) }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 860.dp).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text(t("Karşılaştırmak için iki tarama seçin.", "Pick two scans to compare."), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(scans, key = { it.scannedAt }) { s ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = s.scannedAt in picked, onCheckedChange = { on ->
                                if (on) { picked.add(s.scannedAt); while (picked.size > 2) picked.removeAt(0) } else picked.remove(s.scannedAt)
                            })
                            Column(Modifier.weight(1f)) {
                                Text(t("${s.versionName ?: "?"} (${s.versionCode ?: "?"}) · puan ${s.score}", "${s.versionName ?: "?"} (${s.versionCode ?: "?"}) · score ${s.score}"), style = MaterialTheme.typography.bodyMedium)
                                Text(formatTime(s.scannedAt) + if (s.fromInstalled) t(" · kurulu uygulama", " · installed app") else t(" · ${s.fileName ?: "dosya"}", " · ${s.fileName ?: "file"}"), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                val chosen = scans.filter { it.scannedAt in picked }.sortedBy { it.scannedAt }
                if (chosen.size == 2) item { DiffCard(VersionDiff.compare(chosen[0], chosen[1]), t("Seçilen iki tarama arasındaki fark", "Difference between the two selected scans")) }
                item {
                    OutlinedButton(onClick = { HistoryStore.deletePackage(ctx, pkg); onBack() }, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                        Text(t("Bu uygulamanın geçmişini sil", "Delete this app's history"))
                    }
                }
            }
        }
    }
}
