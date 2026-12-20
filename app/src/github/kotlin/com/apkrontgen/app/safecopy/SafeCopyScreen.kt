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
import com.apkrontgen.core.i18n.t

@Composable
fun SafeCopyScreen(report: Report, source: Uri, onBack: () -> Unit, vm: SafeCopyViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val options = remember(report) { vm.options(report) }
    val checked = remember(report) { mutableStateMapOf<String, Boolean>().apply { options.forEach { put(it.id, it.defaultOn) } } }
    val back = { vm.reset(); onBack() }

    Scaffold(topBar = { BackTopBar(t("Temizlenmiş kopya", "Cleaned copy"), back) }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(t("Bilmeniz gerekenler", "What you should know"), style = MaterialTheme.typography.titleSmall)
                        ApkCleaner.WARNINGS.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            when (val s = state) {
                SafeCopyState.Choosing, is SafeCopyState.Failed -> {
                    if (options.isEmpty()) item {
                        Text(t("Bu APK'de ayıklanabilecek bir manifest bulgusu yok. Riskleri kodun içindeyse kopya bunları değiştiremez.", "This APK has no manifest findings that can be removed. If its risks are inside the code, a copy can't change them."))
                    } else {
                        item { Text(t("Yapılacak değişiklikler (${options.size})", "Changes to make (${options.size})"), style = MaterialTheme.typography.titleMedium) }
                        items(options, key = { it.id }) { o ->
                            Card(Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.Top) {
                                    Checkbox(checked = checked[o.id] == true, onCheckedChange = { checked[o.id] = it })
                                    Column(Modifier.padding(top = 10.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(o.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(o.reason, style = MaterialTheme.typography.bodySmall)
                                        Text(t("Olası etki: ${o.sideEffect}", "Possible effect: ${o.sideEffect}"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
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
                            ) { Text(t("Kopyayı hazırla ve yeniden tara", "Make the copy and scan it again")) }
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
                                Text(t("Yapılan değişiklikler (${s.changes.size})", "Changes made (${s.changes.size})"), style = MaterialTheme.typography.titleSmall)
                                s.changes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(t("Kopyada kalan bulgular (${s.after.findings.size})", "Findings left in the copy (${s.after.findings.size})"), style = MaterialTheme.typography.titleSmall)
                                if (s.after.findings.isEmpty()) Text(t("Kural setiyle bulgu kalmadı; bu yine de kesin güvenli olduğu anlamına gelmez.", "No findings left with the rule set; this still doesn't mean it is completely safe."), style = MaterialTheme.typography.bodySmall)
                                s.after.findings.forEach { Text("• ${it.title}", style = MaterialTheme.typography.bodySmall) }
                                Text(
                                    t("Kalan bulguların çoğu ağ bağlantısıyla ilgiliyse, kopyayı yalıtılmış alanda \"internetsiz\" çalıştırmak bunları da etkisiz bırakır. " +
                                        "Şifrelenmiş, sonradan indirilen veya yansıma ile yapılan çağrılara temizlik ulaşamaz.", "If most remaining findings are about network connections, running the copy \"without internet\" in the isolated space also neutralizes them. Cleaning can't reach encrypted code, code downloaded later, or calls made through reflection."),
                                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                            Button(onClick = vm::sendToIsolation, modifier = Modifier.fillMaxWidth()) { Text(t("Yalıtılmış alana gönder (önerilen)", "Send to isolated space (recommended)")) }
                            OutlinedButton(onClick = vm::saveToDownloads, modifier = Modifier.fillMaxWidth()) { Text(t("İndirilenler'e kaydet", "Save to Downloads")) }
                            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                            OutlinedButton(onClick = vm::reset, modifier = Modifier.fillMaxWidth()) { Text(t("Seçenekleri değiştir", "Change options")) }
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
            Text(t("Önce / sonra", "Before / after"), style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Score(t("Orijinal", "Original"), before)
                Text("→", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 16.dp))
                Score(t("Temiz kopya", "Cleaned copy"), after)
            }
            Text(t("Bulgu sayısı: ${before.findings.size} → ${after.findings.size}", "Number of findings: ${before.findings.size} → ${after.findings.size}"), style = MaterialTheme.typography.bodySmall)
            val verdict = when {
                after.level == RiskLevel.VERY_HIGH -> t("Temiz kopya da çok yüksek riskli: riskler kodun içinde. Kurmamanızı öneririm.", "The cleaned copy is still very high risk: the risks are in the code. I recommend not installing it.")
                after.level == RiskLevel.HIGH -> t("Temiz kopya hâlâ yüksek riskli. Kuracaksanız yalnızca yalıtılmış alana kurun.", "The cleaned copy is still high risk. If you install it, install it only in the isolated space.")
                else -> t("Risk düştü. Yine de yalnızca yalıtılmış alana kurmanızı öneririm.", "The risk went down. Still, I recommend installing it only in the isolated space.")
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
