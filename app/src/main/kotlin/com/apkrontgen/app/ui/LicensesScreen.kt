package com.apkrontgen.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.apkrontgen.app.licenses.Licenses
import com.apkrontgen.core.i18n.t

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val entries = remember { Licenses.load(context) }
    Scaffold(topBar = { BackTopBar(t("Lisanslar", "Licenses"), onBack) }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            item {
                Text(
                    t("APK Röntgen aşağıdaki açık kaynak bileşenleri kullanır.", "APK Röntgen uses the open-source components below."),
                    Modifier.padding(vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            items(entries) { e ->
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(e.name, style = MaterialTheme.typography.titleSmall)
                        Text(e.artifact, style = MaterialTheme.typography.bodySmall)
                        Text(t("Lisans: ${e.license}", "License: ${e.license}"), style = MaterialTheme.typography.bodyMedium)
                        Text(e.url, style = MaterialTheme.typography.bodySmall)
                        e.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}
