package com.apkrontgen.app.safecopy

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apkrontgen.app.ui.BackTopBar
import com.apkrontgen.cleaner.ApkCleaner
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.RiskLevel

@Composable
fun SafeCopyScreen(report: Report, source: Uri, onBack: () -> Unit, vm: SafeCopyViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val options = remember(report) { vm.options(report) }
    val checked = remember(report) { mutableStateMapOf<String, Boolean>().apply { options.forEach { put(it.id, it.defaultOn) } } }
    val back = { vm.reset(); onBack() }

    Scaffold(topBar = { BackTopBar("Temizlenmiş kopya", back) }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Bilmeniz gerekenler", style = MaterialTheme.typography.titleSmall)
                        ApkCleaner.WARNINGS.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            when (val s = state) {
                SafeCopyState.Choosing, is SafeCopyState.Failed -> {
                    if (options.isEmpty()) item {
                        Text("Bu APK'de ayıklanabilecek bir manifest bulgusu yok. Riskleri kodun içindeyse kopya bunları değiştiremez.")
                    } else {
                        item { Text("Yapılacak değişiklikler (${options.size})", style = MaterialTheme.typography.titleMedium) }
                        items(options, key = { it.id }) { o ->
                            Card(Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.Top) {
                                    Checkbox(checked = checked[o.id] == true, onCheckedChange = { checked[o.id] = it })
                                    Column(Modifier.padding(top = 10.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(o.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(o.reason, style = MaterialTheme.typography.bodySmall)
                                        Text("Olası etki: ${o.sideEffect}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                            }
                        }
                        if (s is SafeCopyState.Failed) item { Text(s.message, color = MaterialTheme.colorScheme.error) }
                        item {
                            Button(
                                onClick = { vm.build(report, source, options.filter { checked[it.id] == true }) },
                                enabled = checked.values.any { it },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            ) { Text("Kopyayı hazırla ve yeniden tara") }
                        }
                    }
                }
                is SafeCopyState.Working -> item {
                    Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator()
                        Text(s.step, Modifier.padding(start = 16.dp))
                    }
                }
                is SafeCopyState.Ready -> {
                    item { BeforeAfter(s.before, s.after) }
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Yapılan değişiklikler (${s.changes.size})", style = MaterialTheme.typography.titleSmall)
                                s.changes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Kopyada kalan bulgular (${s.after.findings.size})", style = MaterialTheme.typography.titleSmall)
                                if (s.after.findings.isEmpty()) Text("Kural setiyle bulgu kalmadı; bu yine de kesin güvenli olduğu anlamına gelmez.", style = MaterialTheme.typography.bodySmall)
                                s.after.findings.forEach { Text("• ${it.title}", style = MaterialTheme.typography.bodySmall) }
                                Text(
                                    "Kalan bulguların çoğu ağ bağlantısıyla ilgiliyse, kopyayı yalıtılmış alanda \"internetsiz\" çalıştırmak bunları da etkisiz bırakır. " +
                                        "Şifrelenmiş, sonradan indirilen veya yansıma ile yapılan çağrılara temizlik ulaşamaz.",
                                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                            Button(onClick = vm::sendToIsolation, modifier = Modifier.fillMaxWidth()) { Text("Yalıtılmış alana gönder (önerilen)") }
                            OutlinedButton(onClick = vm::saveToDownloads, modifier = Modifier.fillMaxWidth()) { Text("İndirilenler'e kaydet") }
                            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                            OutlinedButton(onClick = vm::reset, modifier = Modifier.fillMaxWidth()) { Text("Seçenekleri değiştir") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BeforeAfter(before: Report, after: Report) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Önce / sonra", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Score("Orijinal", before)
                Text("→", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 16.dp))
                Score("Temiz kopya", after)
            }
            Text("Bulgu sayısı: ${before.findings.size} → ${after.findings.size}", style = MaterialTheme.typography.bodySmall)
            val verdict = when {
                after.level == RiskLevel.VERY_HIGH -> "Temiz kopya da çok yüksek riskli: riskler kodun içinde. Kurmamanızı öneririm."
                after.level == RiskLevel.HIGH -> "Temiz kopya hâlâ yüksek riskli. Kuracaksanız yalnızca yalıtılmış alana kurun."
                else -> "Risk düştü. Yine de yalnızca yalıtılmış alana kurmanızı öneririm."
            }
            Text(verdict, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun Score(label: String, r: Report) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text("${r.score}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text(r.level.label, style = MaterialTheme.typography.bodySmall)
    }
}
