package com.apkrontgen.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.apkrontgen.core.i18n.t

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(topBar = { BackTopBar(t("Hakkında ve gizlilik", "About and privacy"), onBack) }) { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section(t("Ne yapar?", "What does it do?"), t("APK dosyasını kurmadan önce okur; hangi izinleri istediğini, nasıl imzalandığını " +
                "ve neler yapabileceğini sade Türkçe ile anlatır.", "It reads an APK file before you install it and explains in plain language which permissions it asks for, how it is signed and what it can do."))
            Section(t("Gizlilik", "Privacy"), t("Uygulamanın internet izni yoktur. İncelediğiniz dosya, özeti (hash) veya rapor " +
                "telefonunuzdan dışarı gönderilmez. Takip, analitik veya reklam bileşeni yoktur. Tarama geçmişi " +
                "(izinler, takipçiler, adresler ve puanın özeti) yalnızca bu telefonda tutulur, yedeklenmez; Geçmiş ekranından silinebilir.", "The app has no internet permission. The file you check, its hash and the report never leave your phone. There are no tracking, analytics or ad components. Scan history (a summary of permissions, trackers, addresses and the score) is kept only on this phone, is not backed up, and can be deleted from the History screen."))
            AutoScanSection()
            RulePackSection()
            Section(t("Sınırlar", "Limits"), t("Bu bir statik analizdir: uygulama çalıştırılmaz. Sonradan internetten indirilen kod " +
                "veya şifrelenmiş/paketlenmiş kod görülemez. Rapor hiçbir zaman güvenlik garantisi vermez; " +
                "risk seviyesini ve gerekçesini gösterir.", "This is a static analysis: the app is not run. Code downloaded from the internet later, or encrypted/packed code, cannot be seen. The report never gives a safety guarantee; it shows the risk level and the reasons."))
        }
    }
}

/** V18: kural paketi durumu, dosyadan içe aktarma ve yerleşik kurallara dönüş. İnternet gerekmez. */
@Composable
private fun AutoScanSection() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var on by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.apkrontgen.app.otomatik.AutoScan.isEnabled(ctx)) }
    val notifPerm = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(t("Yeni uygulamaları otomatik tara", "Scan new apps automatically"), style = MaterialTheme.typography.titleMedium)
            Text(t("Kurulan veya güncellenen uygulama telefonda taranır, sonuç bildirimle gelir. Şüpheli veya zararlı görünenler " +
                "ayrı ve sesli bildirimle; belirti çıkmayanlar tek sessiz bildirimde. Android, tarama sıklığını en çok 15 dakikada bire " +
                "sınırlar; uygulama açıksa hemen taranır.", "Installed or updated apps are scanned on the phone and the result comes as a notification. Suspicious or malicious ones get their own alerting notification; apps with no signs share one silent notification. Android limits this to at most every 15 minutes; if the app is open, scanning starts right away."),
                style = MaterialTheme.typography.bodySmall)
        }
        androidx.compose.material3.Switch(checked = on, onCheckedChange = { v ->
            on = v
            com.apkrontgen.app.otomatik.AutoScan.setEnabled(ctx, v)
            if (v && android.os.Build.VERSION.SDK_INT >= 33) notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        })
    }
}

@Composable
private fun RulePackSection() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var info by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.apkrontgen.app.analysis.RuleSets.info(ctx)) }
    var msg by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            msg = com.apkrontgen.app.analysis.RuleSets.import(ctx, uri).fold({ it }, { it.message ?: t("Paket içe aktarılamadı.", "Couldn't import the pack.") })
            info = com.apkrontgen.app.analysis.RuleSets.info(ctx)
        }
    }
    Text(t("Kural paketi", "Rule pack"), style = MaterialTheme.typography.titleMedium)
    Text(
        if (info.fromPack) t("İçe aktarılan paket ${info.packVersion} · kurallar ${info.rulesVersion} · ${info.createdAt?.take(10)} · özet ${info.digest}",
            "Imported pack ${info.packVersion} · rules ${info.rulesVersion} · ${info.createdAt?.take(10)} · digest ${info.digest}")
        else t("Yerleşik kurallar ${info.rulesVersion}", "Built-in rules ${info.rulesVersion}"),
        style = MaterialTheme.typography.bodyMedium,
    )
    Text(
        t("Yeni kurallar internet olmadan eklenir: GitHub sürüm sayfasından .arpack dosyasını indirip burada seçin. Yalnızca APK Röntgen'in anahtarıyla imzalı paketler kabul edilir; değiştirilmiş paket reddedilir.",
            "New rules are added without internet: download the .arpack file from the GitHub release page and choose it here. Only packs signed with APK Röntgen's key are accepted; a modified pack is rejected.") +
            if (info.testKey) t(" (Bu test sürümü test anahtarını kullanıyor.)", " (This test build uses the test key.)") else "",
        style = MaterialTheme.typography.bodySmall,
    )
    androidx.compose.material3.OutlinedButton(onClick = { picker.launch(arrayOf("application/octet-stream", "application/json", "*/*")) }) {
        Text(t("Kural paketini dosyadan içe aktar", "Import a rule pack from a file"))
    }
    if (info.fromPack) androidx.compose.material3.OutlinedButton(onClick = {
        com.apkrontgen.app.analysis.RuleSets.resetToBuiltin(ctx); info = com.apkrontgen.app.analysis.RuleSets.info(ctx)
        msg = t("Yerleşik kurallara dönüldü.", "Switched back to the built-in rules.")
    }) { Text(t("Yerleşik kurallara dön", "Switch back to built-in rules")) }
    msg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun Section(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(body, style = MaterialTheme.typography.bodyMedium)
}
