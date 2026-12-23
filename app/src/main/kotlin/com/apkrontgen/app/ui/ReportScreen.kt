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
import androidx.compose.material3.OutlinedButton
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
import com.apkrontgen.core.i18n.t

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
    /** V13: ana telefonda koruma (yalnızca GitHub sürümü). */
    onGuard: (() -> Unit)? = null,
    guardMessage: String? = null,
) {
    Scaffold(topBar = { BackTopBar(t("İnceleme raporu", "Check report"), onBack) }) { pad ->
        // Tablet ve yatay ekranda rapor okunaklı genişlikte ortalanır.
        // V20: geniş ekranda (Tab S10+ yatay) iki bölme: solda karar, gerekçe ve öneriler; sağda bulgular ve ayrıntılar.
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 1000
        if (wide) androidx.compose.foundation.layout.Row(Modifier.padding(pad).fillMaxSize()) {
            ReportBody(report, Modifier.weight(0.46f), onPickAnother, onIsolate, isolateMessage, onSafeCopy, showSafeCopy, diff = diff, onGuard = onGuard, guardMessage = guardMessage, part = ReportPart.SUMMARY)
            ReportBody(report, Modifier.weight(0.54f), part = ReportPart.DETAILS)
        } else Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            ReportBody(report, Modifier.widthIn(max = 860.dp), onPickAnother, onIsolate, isolateMessage, onSafeCopy, showSafeCopy, diff = diff, onGuard = onGuard, guardMessage = guardMessage)
        }
    }
}

/** V20: geniş ekranda raporun hangi bölümü gösterilir. */
enum class ReportPart { ALL, SUMMARY, DETAILS }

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
    onGuard: (() -> Unit)? = null,
    guardMessage: String? = null,
    part: ReportPart = ReportPart.ALL,
) {
    val f = report.facts
    val sum = part != ReportPart.DETAILS
    val det = part != ReportPart.SUMMARY
    run {
        LazyColumn(
            modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (sum) {
            extra?.let { e -> item { e() } }
            item { AppHeader(report) }
            report.installSourceNote?.let { n -> item { Text(n, style = MaterialTheme.typography.bodySmall) } }
            item { ShareRow(report, diff) }
            item { ScoreCard(report) }
            // V8: aynı uygulamanın önceki taramasına göre fark (imza değişimi en üstte).
            diff?.let { d -> item { DiffCard(d) } }
            // V19: karar → gerekçe (kalıp/birleşim/belirti) → bulgu → kanıt zinciri, puanın hemen altında.
            item { ExplanationCard(report) }
            report.verdict?.let { v -> item { VerdictCard(v) } }
            if (report.contributions.isNotEmpty() || report.combos.isNotEmpty()) item { ScoreExplanationCard(report) }
            item { LimitationsCard(report.limitations) }
            if (f.extractionWarnings.isNotEmpty()) item {
                InfoCard(t("Okunamayan kısımlar", "Parts that couldn't be read"), f.extractionWarnings.joinToString("\n• ", prefix = "• ") +
                    t("\nBu kısımlar rapora dahil edilemedi; bu da bir uyarı işaretidir.", "\nThese parts couldn't be included in the report; this is a warning sign in itself."))
            }
            }
            // V12: zararlı yazılım belirtileri ve gizlilik notları ayrı (Ekrem: amaç zararlı mı değil mi algılamak).
            if (det) {
            val indicators = report.indicators
            val notes = report.privacyNotes
            item {
                Text(
                    if (indicators.isEmpty()) t("Zararlı yazılım belirtisi bulunmadı", "No signs of malware found")
                    else t("Zararlı yazılım belirtileri (${indicators.size})", "Signs of malware (${indicators.size})"),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(indicators, key = { it.ruleId }) { FindingCard(it) }
            if (notes.isNotEmpty()) item { PrivacyNotesCard(notes) }
            item { TrackersCard(report) }
            item { SignatureCard(report) }
            report.facts.code?.let { code -> item { CodeCard(code) } }
            item { PermissionsCard(report) }
            }
            if (sum) {
            // V12: koruma seçenekleri (yalıtılmış alan, internetsiz, temizlenmiş kopya) yalnızca şüpheli/zararlı
            // sonuçta öne çıkar; diğerlerinde istenirse açılan tek bir düğmenin arkasında durur.
            if (onIsolate != null || showSafeCopy || onGuard != null) item {
                var showProtect by rememberSaveable(report.facts.source.sha256) { mutableStateOf(report.level >= RiskLevel.HIGH) }
                var showProfile by rememberSaveable(report.facts.source.sha256) { mutableStateOf(onGuard == null) }
                if (!showProtect) OutlinedButton(onClick = { showProtect = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(t("Koruma seçeneklerini göster", "Show protection options"))
                } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // V13: önerilen yol ana telefonda koruma (ikinci profil yok). İş profili isteğe bağlı.
                    if (onGuard != null) GuardCard(report, onGuard, guardMessage)
                    if (showSafeCopy) SafeCopyEntryCard(onSafeCopy)
                    if (onIsolate != null) {
                        if (!showProfile) OutlinedButton(onClick = { showProfile = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(t("İş profiline kur (isteğe bağlı)", "Install in a work profile (optional)"))
                        } else IsolationCard(report, onIsolate, isolateMessage)
                    }
                }
            }
            if (onPickAnother != null) item {
                Button(onClick = onPickAnother, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                    Text(t("Başka bir APK incele", "Check another APK"))
                }
            } else item { Spacer(Modifier.padding(12.dp)) }
            }
            if (part == ReportPart.DETAILS) item { Spacer(Modifier.padding(12.dp)) }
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
            listOfNotNull(m.versionName?.let { t("Sürüm $it", "Version $it") }, m.targetSdk?.let { t("hedef Android API $it", "target Android API $it") }).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
        )
        Text("${s.fileName ?: "?"} · ${formatSize(s.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
        // V24: parça APK'ler (kurulu uygulamanın bölünmüş parçaları veya APKS/XAPK paketi).
        report.facts.archive.splits.takeIf { it.isNotEmpty() }?.let { sp ->
            Text(t("Ana APK + ${sp.size} parça birlikte incelendi", "Base APK + ${sp.size} parts inspected together"), style = MaterialTheme.typography.bodySmall)
        }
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
                Text(t("${report.indicators.size} zararlı belirtisi · ${report.privacyNotes.size} gizlilik notu · ${report.trackers.size} takipçi",
                    "${report.indicators.size} malware signs · ${report.privacyNotes.size} privacy notes · ${report.trackers.size} trackers"), style = MaterialTheme.typography.bodySmall)
                if (report.scoreIsProvisional) Text(
                    t("Ön puan: puanlama modeli yüklenemedi.", "Provisional score: the scoring model couldn't be loaded."),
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
            Text(t("Ne yapmalısın?", "What should you do?"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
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
            Text(t("Puan nasıl hesaplandı?", "How was the score calculated?"), style = MaterialTheme.typography.titleSmall)
            if (report.combos.isNotEmpty()) {
                Text(t("Birlikte daha tehlikeli:", "More dangerous together:"), style = MaterialTheme.typography.labelLarge)
                report.combos.forEach { c ->
                    Text("• ${c.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(c.description, style = MaterialTheme.typography.bodySmall)
                }
            }
            AnimatedVisibility(open) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(t("Puana en çok katkı verenler:", "Biggest contributors to the score:"), style = MaterialTheme.typography.labelLarge)
                    report.contributions.take(5).forEach { c ->
                        Text("+${"%.0f".format(c.points)}  ${c.title}", style = MaterialTheme.typography.bodySmall)
                    }
                    report.combos.forEach { Text(t("+${"%.0f".format(it.points)}  Birleşim: ${it.title}", "+${"%.0f".format(it.points)}  Combination: ${it.title}"), style = MaterialTheme.typography.bodySmall) }
                    report.floorReason?.let { Text(t("Alt sınır uygulandı: $it", "Minimum score applied: $it"), style = MaterialTheme.typography.bodySmall) }
                    Text(
                        t("Puanı zararlı yazılım belirtileri belirler. Gizlilik notları hepsi birlikte en fazla küçük bir pay katar; " +
                            "tek başına bir uygulamayı Düşük'ün üstüne çıkaramaz. Kurulum kaynağı (Play veya dosya) puanı değiştirmez. " +
                            "Model sürümü: ${report.scoreModelVersion ?: "-"}.", "The score is driven by signs of malware. Privacy notes together add only a small share and can't lift an app above Low on their own. The install source (Play or a file) doesn't change the score. Model version: ${report.scoreModelVersion ?: "-"}."),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Text(if (open) t("Gizle", "Hide") else t("Ayrıntıları göster", "Show details"), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun LimitationsCard(items: List<String>) {
    var open by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable { open = !open }) {
        Column(Modifier.padding(16.dp)) {
            Text(t("Bu rapor güvenlik garantisi vermez", "This report gives no safety guarantee"), style = MaterialTheme.typography.titleSmall)
            Text(items.first(), style = MaterialTheme.typography.bodySmall)
            AnimatedVisibility(open) {
                Text(items.drop(1).joinToString("\n• ", prefix = "• "), style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp))
            }
            Text(if (open) t("Daha az göster", "Show less") else t("Sınırları göster", "Show limits"), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun ExplanationCard(report: Report) {
    val ex = report.explanation
    val alarm = ex.basis == com.apkrontgen.rules.Explanation.Basis.PATTERN
    val fg = if (alarm) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
    var open by rememberSaveable(report.facts.source.sha256) { mutableStateOf(alarm) }
    Card(
        Modifier.fillMaxWidth().clickable { open = !open },
        colors = CardDefaults.cardColors(containerColor = if (alarm) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t("Neden bu sonuç?", "Why this result?"), style = MaterialTheme.typography.labelLarge, color = fg)
            Text(ex.verdictLine, style = MaterialTheme.typography.titleMedium, color = fg)
            ex.reasons.forEachIndexed { i, r ->
                Text("${i + 1}. ${r.title}", style = MaterialTheme.typography.titleSmall, color = fg, modifier = Modifier.padding(top = 4.dp))
                Text(r.why, style = MaterialTheme.typography.bodyMedium, color = fg)
                AnimatedVisibility(open) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        r.steps.forEach { s ->
                            Text("• ${s.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = fg)
                            if (r.kind != com.apkrontgen.rules.Explanation.Basis.INDICATORS)
                                Text(s.why, style = MaterialTheme.typography.bodySmall, color = fg, modifier = Modifier.padding(start = 12.dp))
                            s.evidence.forEach { e ->
                                Text("${e.source}: ${e.value}" + (e.detail?.let { " ($it)" } ?: ""), style = MaterialTheme.typography.bodySmall,
                                    color = fg, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
            }
            Text(ex.caveat, style = MaterialTheme.typography.labelSmall, color = fg)
            if (ex.reasons.isNotEmpty()) Text(if (open) t("Kanıtları gizle", "Hide evidence") else t("Kanıtları göster", "Show evidence"),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun GuardCard(report: Report, onGuard: () -> Unit, message: String?) {
    val installed = report.context.installed
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t("Ana telefonda koru", "Protect on the main phone"), style = MaterialTheme.typography.titleSmall)
            Text(
                if (installed) t("İkinci profil gerekmez: bu uygulamanın internetini, izinlerini ve arka planda çalışmasını APK Röntgen'den kapatın. Hepsi geri alınabilir.",
                    "No second profile needed: turn off this app's internet, permissions and background running from APK Röntgen. Everything can be undone.")
                else t("Uygulamayı ana telefona kurar ve ilk açılıştan önce internetini, izinlerini ve arka planda çalışmasını kapatır. Hepsi geri alınabilir.",
                    "Installs the app on the main phone and turns off its internet, permissions and background running before first launch. Everything can be undone."),
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = onGuard, modifier = Modifier.fillMaxWidth()) {
                Text(if (installed) t("Bu uygulamayı koru", "Protect this app") else t("Kur ve koru", "Install and protect"))
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun PrivacyNotesCard(notes: List<Finding>) {
    var open by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable { open = !open }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t("Gizlilik notları (${notes.size})", "Privacy notes (${notes.size})"), style = MaterialTheme.typography.titleSmall)
            Text(
                t("İzinler, reklam/analiz bileşenleri, web görünümü gibi normal uygulamalarda da sık görülen özellikler. " +
                    "Tek başına zararlı olduğunu göstermez.", "Features common in normal apps too, such as permissions, ad/analytics components and web views. On their own they don't indicate malware."),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(notes.joinToString(" · ") { it.title }, style = MaterialTheme.typography.bodySmall)
            AnimatedVisibility(open) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    notes.forEach { FindingCard(it) }
                }
            }
            Text(if (open) t("Gizle", "Hide") else t("Ayrıntıları göster", "Show details"), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun FindingCard(f: Finding) {
    var open by rememberSaveable(f.ruleId) { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable { open = !open }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (f.informational) Text(t("Gizlilik notu", "Privacy note"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                else SeverityChip(f.severity)
                Spacer(Modifier.width(8.dp))
                Text(f.category.label, style = MaterialTheme.typography.labelMedium)
            }
            Text(f.title, style = MaterialTheme.typography.titleSmall)
            Text(f.description, style = MaterialTheme.typography.bodyMedium)
            Text(t("Ne yapmalısın: ${f.advice}", "What to do: ${f.advice}"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            AnimatedVisibility(open) {
                Column(Modifier.padding(top = 4.dp)) {
                    HorizontalDivider()
                    Text(t("Kanıt", "Evidence"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    f.evidence.forEach { e ->
                        Text(e.value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        e.detail?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                    }
                    Text(t("Kural: ${f.ruleId}", "Rule: ${f.ruleId}"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Text(if (open) t("Kanıtı gizle", "Hide evidence") else t("Kanıtı göster (${f.evidence.size})", "Show evidence (${f.evidence.size})"), style = MaterialTheme.typography.labelMedium,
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
            Text(t("İmza", "Signature"), style = MaterialTheme.typography.titleSmall)
            Text(
                (if (s.verified) t("İmza doğrulandı", "Signature verified") else t("İmza doğrulanamadı", "Signature could not be verified")) +
                    if (s.schemes.isNotEmpty()) t(" · şema: ", " · scheme: ") + s.schemes.joinToString { if (it == 31) "v3.1" else "v$it" } else "",
                style = MaterialTheme.typography.bodyMedium,
            )
            s.certificates.firstOrNull()?.let { Text(it.subject, style = MaterialTheme.typography.bodySmall) }
            AnimatedVisibility(open) {
                Column {
                    s.certificates.forEach { c ->
                        Text(t("Sertifika: ${c.subject}", "Certificate: ${c.subject}"), style = MaterialTheme.typography.bodySmall)
                        Text(t("Veren: ${c.issuer}", "Issuer: ${c.issuer}"), style = MaterialTheme.typography.bodySmall)
                        Text(t("Geçerlilik: ${c.notBefore} – ${c.notAfter}", "Valid: ${c.notBefore} – ${c.notAfter}"), style = MaterialTheme.typography.bodySmall)
                        Text(t("Anahtar: ${c.publicKeyAlgorithm} ${c.publicKeyBits ?: ""} · ${c.signatureAlgorithm}", "Key: ${c.publicKeyAlgorithm} ${c.publicKeyBits ?: ""} · ${c.signatureAlgorithm}"), style = MaterialTheme.typography.bodySmall)
                        Text("SHA-256: ${c.sha256}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    }
                    s.errors.take(5).forEach { Text(t("Hata: $it", "Error: $it"), style = MaterialTheme.typography.labelSmall) }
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
                if (list.isEmpty()) t("Bilinen takipçi bulunamadı", "No known trackers found") else t("Bu uygulamada ${list.size} takipçi var", "This app has ${list.size} tracker(s)"),
                style = MaterialTheme.typography.titleSmall,
            )
            if (list.isEmpty()) Text(
                t("Listemizdeki takip ve reklam bileşenlerinden hiçbiri görülmedi. Gizlenmiş kodda bulunamamış olabilir.", "None of the tracking and ad components on our list were seen. They may still be hidden in obfuscated code."),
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
            Text(t("Kod ve adresler", "Code and addresses"), style = MaterialTheme.typography.titleSmall)
            Text(t("${code.dexFiles} kod dosyası, ${code.classCount} sınıf, ${code.urls.size} adres", "${code.dexFiles} code files, ${code.classCount} classes, ${code.urls.size} addresses"), style = MaterialTheme.typography.bodyMedium)
            AnimatedVisibility(open) {
                Column {
                    code.urls.take(50).forEach {
                        Text(it.value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    }
                    if (code.urls.size > 50) Text(t("… ve ${code.urls.size - 50} adres daha", "… and ${code.urls.size - 50} more addresses"), style = MaterialTheme.typography.labelSmall)
                    code.scanErrors.forEach { Text(t("Okunamadı: $it", "Couldn't read: $it"), style = MaterialTheme.typography.labelSmall) }
                }
            }
            Text(if (open) t("Gizle", "Hide") else t("Adresleri göster", "Show addresses"), style = MaterialTheme.typography.labelMedium,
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
            Text(t("İstenen tüm izinler (${perms.size})", "All requested permissions (${perms.size})"), style = MaterialTheme.typography.titleSmall)
            AnimatedVisibility(open) {
                Column(Modifier.padding(top = 6.dp)) {
                    perms.forEach { Text(it.name, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                }
            }
            Text(if (open) t("Gizle", "Hide") else t("Listeyi göster", "Show list"), style = MaterialTheme.typography.labelMedium,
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
    else -> t("$b bayt", "$b bytes")
}

/** V9: raporu PDF veya metin olarak paylaş (kullanıcının seçtiği uygulamaya). */
@Composable
private fun ShareRow(report: Report, diff: com.apkrontgen.rules.VersionDiff?) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var msg by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.OutlinedButton(onClick = {
                runCatching { ctx.startActivity(com.apkrontgen.app.analysis.ReportShare.sharePdf(ctx, report, diff)) }
                    .onFailure { msg = com.apkrontgen.core.i18n.t("PDF hazırlanamadı: ", "Could not create PDF: ") + it.message }
            }) { Text(com.apkrontgen.core.i18n.t("PDF paylaş", "Share PDF")) }
            androidx.compose.material3.OutlinedButton(onClick = {
                runCatching { ctx.startActivity(com.apkrontgen.app.analysis.ReportShare.shareText(ctx, report, diff)) }
                    .onFailure { msg = com.apkrontgen.core.i18n.t("Metin hazırlanamadı: ", "Could not create text: ") + it.message }
            }) { Text(com.apkrontgen.core.i18n.t("Metin paylaş", "Share text")) }
        }
        msg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
