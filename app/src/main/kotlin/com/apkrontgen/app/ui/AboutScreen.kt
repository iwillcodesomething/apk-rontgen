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

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(topBar = { BackTopBar("Hakkında ve gizlilik", onBack) }) { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("Ne yapar?", "APK dosyasını kurmadan önce okur; hangi izinleri istediğini, nasıl imzalandığını " +
                "ve neler yapabileceğini sade Türkçe ile anlatır.")
            Section("Gizlilik", "Uygulamanın internet izni yoktur. İncelediğiniz dosya, özeti (hash) veya rapor " +
                "telefonunuzdan dışarı gönderilmez. Takip, analitik veya reklam bileşeni yoktur. Tarama geçmişi " +
                "(izinler, takipçiler, adresler ve puanın özeti) yalnızca bu telefonda tutulur, yedeklenmez; Geçmiş ekranından silinebilir.")
            Section("Sınırlar", "Bu bir statik analizdir: uygulama çalıştırılmaz. Sonradan internetten indirilen kod " +
                "veya şifrelenmiş/paketlenmiş kod görülemez. Rapor hiçbir zaman \"kesin güvenli\" demez; " +
                "risk seviyesini ve gerekçesini gösterir.")
        }
    }
}

@Composable
private fun Section(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(body, style = MaterialTheme.typography.bodyMedium)
}
