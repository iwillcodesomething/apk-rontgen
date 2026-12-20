package com.apkrontgen.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.apkrontgen.rules.Finding
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.RiskLevel
import com.apkrontgen.rules.Severity
import java.util.Locale

@Composable
fun ReportScreen(
    report: Report,
    onBack: () -> Unit,
    onPickAnother: () -> Unit,
    onIsolate: ((List<String>, Boolean) -> Unit)? = null,
    isolateMessage: String? = null,
    /** Yalnızca GitHub sürümünde dolu; Play sürümünde kart bilgi notu olarak gösterilir. */
    onSafeCopy: (() -> Unit)? = null,
    showSafeCopy: Boolean = false,
    diff: com.apkrontgen.rules.VersionDiff? = null,
) {
    Scaffold(topBar = { BackTopBar("İnceleme raporu", onBack) }) { pad ->
        // Tablet ve yatay ekranda rapor okunaklı genişlikte ortalanır.
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            ReportBody(report, Modifier.widthIn(max = 860.dp), onPickAnother, onIsolate, isolateMessage, onSafeCopy, showSafeCopy, diff = diff)
        }
    }
}

/** Raporun gövdesi: tam ekranda ve tabletteki iki bölmeli düzende ortak kullanılır. */
@Composable
fun ReportBody(
    report: Report,
    modifier: Modifier = Modifier,
    onPickAnother: (() -> Unit)? = null,
    onIsolate: ((List<String>, Boolean) -> Unit)? = null,
    isolateMessage: String? = null,
    onSafeCopy: (() -> Unit)? = null,
    showSafeCopy: Boolean = false,
    extra: (@Composable () -> Unit)? = null,
    diff: com.apkrontgen.rules.VersionDiff? = null,
) {
    val f = report.facts
    run {
        LazyColumn(
            modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            extra?.let { e -> item { e() } }
            item { AppHeader(report) }
            item { ScoreCard(report) }
            // V8: aynı uygulamanın önceki taramasına göre fark (imza değişimi en üstte).
            diff?.let { d -> item { DiffCard(d) } }
            report.verdict?.let { v -> item { VerdictCard(v) } }
            if (report.contributions.isNotEmpty() || report.combos.isNotEmpty()) item { ScoreExplanationCard(report) }
            item { LimitationsCard(report.limitations) }
            if (f.extractionWarnings.isNotEmpty()) item {
                InfoCard("Okunamayan kısımlar", f.extractionWarnings.joinToString("\n• ", prefix = "• ") +
                    "\nBu kısımlar rapora dahil edilemedi; bu da bir uyarı işaretidir.")
            }
            item {
                Text(
                    if (report.findings.isEmpty()) "Bu sürümün kurallarıyla bulgu çıkmadı."
                    else "Bulgular (${report.findings.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(report.findings, key = { it.ruleId }) { FindingCard(it) }
            item { TrackersCard(report) }
            item { SignatureCard(report) }
            report.facts.code?.let { code -> item { CodeCard(code) } }
            item { PermissionsCard(report) }
            if (onIsolate != null) item { IsolationCard(report, onIsolate, isolateMessage) }
            if (showSafeCopy) item { SafeCopyEntryCard(onSafeCopy) }
            if (onPickAnother != null) item {
                Button(onClick = onPickAnother, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                    Text("Başka bir APK incele")
                }
            } else item { Spacer(Modifier.padding(12.dp)) }
        }
    }
}

@Composable
private fun AppHeader(report: Report) {
    val m = report.facts.manifest
    val s = report.facts.source
    Column(Modifier.padding(top = 8.dp)) {
        Text(m.label ?: m.packageName, style = MaterialTheme.typography.headlineSmall)
        Text(m.packageName, style = MaterialTheme.typography.bodyMedium)
        Text(
            listOfNotNull(m.versionName?.let { "Sürüm $it" }, m.targetSdk?.let { "hedef Android API $it" }).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
        )
        Text("${s.fileName ?: "?"} · ${formatSize(s.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
        Text("SHA-256: ${s.sha256}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun ScoreCard(report: Report) {
    val color = levelColor(report.level)
    Card(colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f))) {
        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${report.score}", style = MaterialTheme.typography.displayMedium, color = color, fontWeight = FontWeight.Bold)
            Text("/100", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 16.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Risk: ${report.level.label}", style = MaterialTheme.typography.titleMedium, color = color)
                Text("${report.findings.size} bulgu · ${report.trackers.size} takipçi", style = MaterialTheme.typography.bodySmall)
                if (report.scoreIsProvisional) Text(
                    "Ön puan: puanlama modeli yüklenemedi.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun VerdictCard(v: com.apkrontgen.rules.Verdict) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Ne yapmalısın?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(v.headline, style = MaterialTheme.typography.titleMedium)
            Text(v.summary, style = MaterialTheme.typography.bodyMedium)
            v.steps.forEachIndexed { i, s -> Text("${i + 1}. $s", style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun ScoreExplanationCard(report: Report) {
    var open by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable { open = !open }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Puan nasıl hesaplandı?", style = MaterialTheme.typography.titleSmall)
            if (report.combos.isNotEmpty()) {
                Text("Birlikte daha tehlikeli:", style = MaterialTheme.typography.labelLarge)
                report.combos.forEach { c ->
                    Text("• ${c.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(c.description, style = MaterialTheme.typography.bodySmall)
                }
            }
            AnimatedVisibility(open) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Puana en çok katkı verenler:", style = MaterialTheme.typography.labelLarge)
                    report.contributions.take(5).forEach { c ->
                        Text("+${"%.0f".format(c.points)}  ${c.title}", style = MaterialTheme.typography.bodySmall)
                    }
                    report.combos.forEach { Text("+${"%.0f".format(it.points)}  Birleşim: ${it.title}", style = MaterialTheme.typography.bodySmall) }
                    report.floorReason?.let { Text("Alt sınır uygulandı: $it", style = MaterialTheme.typography.bodySmall) }
                    Text(
                        "Aynı türden bulgular azalan ağırlıkla toplanır ve her türün bir üst sınırı vardır; " +
                            "toplam 0–100 arasına doygun bir eğriyle çevrilir. Model sürümü: ${report.scoreModelVersion ?: "-"}.",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Text(if (open) "Gizle" else "Ayrıntıları göster", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun LimitationsCard(items: List<String>) {
    var open by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable { open = !open }) {
        Column(Modifier.padding(16.dp)) {
            Text("Bu rapor \"kesin güvenli\" demez", style = MaterialTheme.typography.titleSmall)
            Text(items.first(), style = MaterialTheme.typography.bodySmall)
            AnimatedVisibility(open) {
                Text(items.drop(1).joinToString("\n• ", prefix = "• "), style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp))
            }
            Text(if (open) "Daha az göster" else "Sınırları göster", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun FindingCard(f: Finding) {
    var open by rememberSaveable(f.ruleId) { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable { open = !open }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SeverityChip(f.severity)
                Spacer(Modifier.width(8.dp))
                Text(f.category.label, style = MaterialTheme.typography.labelMedium)
            }
            Text(f.title, style = MaterialTheme.typography.titleSmall)
            Text(f.description, style = MaterialTheme.typography.bodyMedium)
            Text("Ne yapmalısın: ${f.advice}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            AnimatedVisibility(open) {
                Column(Modifier.padding(top = 4.dp)) {
                    HorizontalDivider()
                    Text("Kanıt", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    f.evidence.forEach { e ->
                        Text(e.value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        e.detail?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                    }
                    Text("Kural: ${f.ruleId}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Text(if (open) "Kanıtı gizle" else "Kanıtı göster (${f.evidence.size})", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun SignatureCard(report: Report) {
    val s = report.facts.signing
    var open by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable { open = !open }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("İmza", style = MaterialTheme.typography.titleSmall)
            Text(
                (if (s.verified) "İmza doğrulandı" else "İmza doğrulanamadı") +
                    if (s.schemes.isNotEmpty()) " · şema: " + s.schemes.joinToString { if (it == 31) "v3.1" else "v$it" } else "",
                style = MaterialTheme.typography.bodyMedium,
            )
            s.certificates.firstOrNull()?.let { Text(it.subject, style = MaterialTheme.typography.bodySmall) }
            AnimatedVisibility(open) {
                Column {
                    s.certificates.forEach { c ->
                        Text("Sertifika: ${c.subject}", style = MaterialTheme.typography.bodySmall)
                        Text("Veren: ${c.issuer}", style = MaterialTheme.typography.bodySmall)
                        Text("Geçerlilik: ${c.notBefore} – ${c.notAfter}", style = MaterialTheme.typography.bodySmall)
                        Text("Anahtar: ${c.publicKeyAlgorithm} ${c.publicKeyBits ?: ""} · ${c.signatureAlgorithm}", style = MaterialTheme.typography.bodySmall)
                        Text("SHA-256: ${c.sha256}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    }
                    s.errors.take(5).forEach { Text("Hata: $it", style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
    }
}

@Composable
private fun TrackersCard(report: Report) {
    val list = report.trackers
    var open by rememberSaveable { mutableStateOf(true) }
    Card(Modifier.fillMaxWidth().clickable { open = !open }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (list.isEmpty()) "Bilinen takipçi bulunamadı" else "Bu uygulamada ${list.size} takipçi var",
                style = MaterialTheme.typography.titleSmall,
            )
            if (list.isEmpty()) Text(
                "Listemizdeki takip ve reklam bileşenlerinden hiçbiri görülmedi. Gizlenmiş kodda bulunamamış olabilir.",
                style = MaterialTheme.typography.bodySmall,
            )
            AnimatedVisibility(open && list.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    list.groupBy { it.category }.forEach { (cat, items) ->
                        Text(com.apkrontgen.rules.TrackerCategories.labels[cat] ?: cat, style = MaterialTheme.typography.labelLarge)
                        items.forEach { t ->
                            Text("• ${t.name}", style = MaterialTheme.typography.bodyMedium)
                            Text(t.matches.joinToString(), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeCard(code: com.apkrontgen.core.model.CodeFacts) {
    var open by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable { open = !open }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Kod ve adresler", style = MaterialTheme.typography.titleSmall)
            Text("${code.dexFiles} kod dosyası, ${code.classCount} sınıf, ${code.urls.size} adres", style = MaterialTheme.typography.bodyMedium)
            AnimatedVisibility(open) {
                Column {
                    code.urls.take(50).forEach {
                        Text(it.value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    }
                    if (code.urls.size > 50) Text("… ve ${code.urls.size - 50} adres daha", style = MaterialTheme.typography.labelSmall)
                    code.scanErrors.forEach { Text("Okunamadı: $it", style = MaterialTheme.typography.labelSmall) }
                }
            }
            Text(if (open) "Gizle" else "Adresleri göster", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun PermissionsCard(report: Report) {
    val perms = report.facts.manifest.usesPermissions
    var open by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable { open = !open }) {
        Column(Modifier.padding(16.dp)) {
            Text("İstenen tüm izinler (${perms.size})", style = MaterialTheme.typography.titleSmall)
            AnimatedVisibility(open) {
                Column(Modifier.padding(top = 6.dp)) {
                    perms.forEach { Text(it.name, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                }
            }
            Text(if (open) "Gizle" else "Listeyi göster", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SeverityChip(s: Severity) {
    val c = severityColor(s)
    Surface(color = c.copy(alpha = 0.15f), shape = MaterialTheme.shapes.small) {
        Text(s.label, color = c, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

private fun severityColor(s: Severity) = when (s) {
    Severity.CRITICAL -> Color(0xFFB3261E)
    Severity.HIGH -> Color(0xFFD9480F)
    Severity.MEDIUM -> Color(0xFFB7791F)
    Severity.LOW -> Color(0xFF2F6F4E)
    Severity.INFO -> Color(0xFF546E7A)
}

private fun levelColor(l: RiskLevel) = when (l) {
    RiskLevel.VERY_HIGH -> Color(0xFFB3261E)
    RiskLevel.HIGH -> Color(0xFFD9480F)
    RiskLevel.MEDIUM -> Color(0xFFB7791F)
    RiskLevel.LOW -> Color(0xFF2F6F4E)
}

private fun formatSize(b: Long): String = when {
    b >= 1024 * 1024 -> String.format(Locale("tr"), "%.1f MB", b / 1024.0 / 1024.0)
    b >= 1024 -> String.format(Locale("tr"), "%.0f KB", b / 1024.0)
    else -> "$b bayt"
}
