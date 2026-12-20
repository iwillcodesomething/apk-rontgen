package com.apkrontgen.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.apkrontgen.app.BuildConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onLicenses: () -> Unit, onAbout: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("APK Röntgen") }) }) { pad ->
        Column(
            Modifier.padding(pad).padding(24.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Bir APK'yi kurmadan önce telefonun içinde inceleyin.",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Analiz tamamen cihazınızda yapılır. Uygulamanın internet izni yoktur; " +
                    "hiçbir dosya veya bilgi dışarı gönderilmez.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                Text("APK seç (V1'de gelecek)")
            }
            OutlinedButton(onClick = onAbout, modifier = Modifier.fillMaxWidth()) { Text("Hakkında ve gizlilik") }
            OutlinedButton(onClick = onLicenses, modifier = Modifier.fillMaxWidth()) { Text("Lisanslar") }
            Spacer(Modifier.weight(1f))
            Text("Sürüm ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelSmall)
        }
    }
}
