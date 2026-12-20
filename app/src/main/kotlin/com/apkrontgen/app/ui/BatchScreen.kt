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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apkrontgen.app.analysis.BatchItem
import com.apkrontgen.app.analysis.BatchKind
import com.apkrontgen.app.analysis.BatchViewModel
import com.apkrontgen.app.analysis.ItemStatus
import com.apkrontgen.rules.Report

@Composable
fun BatchScreen(vm: BatchViewModel, onOpenReport: (Report, android.net.Uri?) -> Unit, onChangeFolder: () -> Unit, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val done = s.items.count { it.status is ItemStatus.Done }
    Scaffold(topBar = { BackTopBar(s.title, onBack) }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    if (s.kind == BatchKind.INSTALLED) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = s.includeSystemApps, enabled = !s.running, onCheckedChange = { vm.openInstalled(it) })
                            Text("Sistem uygulamalarını da göster", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (s.kind == BatchKind.FOLDER) {
                        OutlinedButton(onClick = onChangeFolder, enabled = !s.running) { Text("Başka klasör seç") }
                        Text(
                            "Not: Android 11 ve sonrasında \"İndirilenler\" klasörünün kendisi seçilemez; içindeki bir alt klasörü " +
                                "seçin veya ana ekrandaki \"Birden çok APK seç\" ile İndirilenler'den dosya seçin.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (s.loading) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Text("Liste hazırlanıyor…")
                    }
                    s.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    if (s.items.isNotEmpty()) {
                        Text("${s.items.size} öğe · $done tarandı", style = MaterialTheme.typography.bodyMedium)
                        if (s.running) {
                            LinearProgressIndicator(progress = { done / s.items.size.toFloat() }, modifier = Modifier.fillMaxWidth())
                            OutlinedButton(onClick = vm::stop) { Text("Durdur") }
                        } else if (done < s.items.size) {
                            Button(onClick = { vm.scan() }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (done == 0) "Hepsini tara" else "Kalanları tara")
                            }
                        }
                    }
                }
            }
            items(s.items, key = { it.id }) { item ->
                BatchRow(item, onClick = {
                    when (item.status) {
                        is ItemStatus.Done -> vm.report(item.id)?.let { onOpenReport(it, (item.source as? com.apkrontgen.app.analysis.ItemSource.Document)?.uri) }
                        is ItemStatus.Waiting, is ItemStatus.Failed -> if (!s.running) vm.scan(listOf(item.id))
                        ItemStatus.Running -> Unit
                    }
                })
            }
            item { Spacer(Modifier.padding(16.dp)) }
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
                    is ItemStatus.Done -> Text("${st.findings} bulgu · ${st.trackers} takipçi · raporu aç", style = MaterialTheme.typography.labelSmall)
                    is ItemStatus.Failed -> Text(st.message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    ItemStatus.Waiting -> Text("Taramak için dokunun", style = MaterialTheme.typography.labelSmall)
                    ItemStatus.Running -> Text("İnceleniyor…", style = MaterialTheme.typography.labelSmall)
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
