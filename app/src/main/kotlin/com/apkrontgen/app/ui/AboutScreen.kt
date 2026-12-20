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
            Section(t("Sınırlar", "Limits"), t("Bu bir statik analizdir: uygulama çalıştırılmaz. Sonradan internetten indirilen kod " +
                "veya şifrelenmiş/paketlenmiş kod görülemez. Rapor hiçbir zaman \"kesin güvenli\" demez; " +
                "risk seviyesini ve gerekçesini gösterir.", "This is a static analysis: the app is not run. Code downloaded from the internet later, or encrypted/packed code, cannot be seen. The report never says \"completely safe\"; it shows the risk level and the reasons."))
        }
    }
}

@Composable
private fun Section(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(body, style = MaterialTheme.typography.bodyMedium)
}
