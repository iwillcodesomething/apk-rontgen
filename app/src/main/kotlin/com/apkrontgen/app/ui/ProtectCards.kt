package com.apkrontgen.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.apkrontgen.app.isolation.PermissionPolicy
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.RiskLevel

/**
 * Katman 1: yalıtılmış alana gönderirken, bulgulardaki izinleri orada kalıcı olarak engelleme seçimi.
 * APK'nin kendisi değişmez.
 */
@Composable
fun IsolationCard(report: Report, onIsolate: (List<String>, Boolean) -> Unit, message: String?) {
    val suggestions = remember(report) { PermissionPolicy.suggestions(report) }
    val notBlockable = remember(report) { PermissionPolicy.notBlockable(report) }
    val checked = remember(report) { mutableStateMapOf<String, Boolean>().apply { suggestions.keys.forEach { put(it, true) } } }
    // Yüksek ve çok yüksek riskte internetsiz çalıştırma varsayılan olarak önerilir.
    var noInternet by remember(report) { mutableStateOf(report.level == RiskLevel.HIGH || report.level == RiskLevel.VERY_HIGH) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Yalıtılmış alanda dene", style = MaterialTheme.typography.titleSmall)
            Text(
                "Kişisel alanınıza kurmak yerine bu APK'yi yalıtılmış alana gönderebilirsiniz. Oradaki uygulama kişisel verilerinizi göremez.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (suggestions.isNotEmpty()) {
                Text("Orada şu izinleri engelle (APK değişmez):", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                suggestions.forEach { (perm, why) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = checked[perm] == true, onCheckedChange = { checked[perm] = it })
                        Column {
                            Text(PermissionPolicy.label(perm), style = MaterialTheme.typography.bodyMedium)
                            Text(why, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Text(
                    "Engellenen izin o uygulamaya orada hiç verilemez; uygulama isterse Android reddeder. Bu izne dayanan özellikler çalışmaz.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = noInternet, onCheckedChange = { noInternet = it })
                Column {
                    Text("İnternetsiz çalıştır", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Uygulama yalıtılmış alanda internete hiç çıkamaz (reklam, takip, uzaktan güncelleme, sunucu bağlantıları kesilir). " +
                            "İnternet isteyen özellikleri çalışmaz; istediğinizde alandan açabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (notBlockable.isNotEmpty()) Text(
                "Bu yolla engellenemeyenler: " + notBlockable.joinToString { it.substringAfterLast('.') } +
                    ". Başka uygulama kurma yetkisi yalıtılmış alanda ayrıca kapatılabilir.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = { onIsolate(checked.filterValues { it }.keys.toList(), noInternet) }, modifier = Modifier.fillMaxWidth()) {
                Text("Yalıtılmış alana gönder")
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
        }
    }
}

/** Katman 2 girişi: temizlenmiş kopya (yalnızca GitHub sürümü). */
@Composable
fun SafeCopyEntryCard(onSafeCopy: (() -> Unit)?) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Daha güvenli bir kopya", style = MaterialTheme.typography.titleSmall)
            if (onSafeCopy != null) {
                Text(
                    "Bulunan riskli izinleri ve takipçi bileşenlerini ayıklayıp yeniden imzalanmış bir kopya üretir, sonra kopyayı yeniden tarar. " +
                        "Uygulamanın kodu değişmez; tamamen güvenli hâle gelmez.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(onClick = onSafeCopy, modifier = Modifier.fillMaxWidth()) { Text("Temizlenmiş kopya hazırla") }
            } else Text(
                "Temizlenmiş kopya yalnızca APK Röntgen'in GitHub sürümünde var (Google Play, uygulamaların başka uygulamaları değiştirmesine izin vermiyor). " +
                    "Bu sürümde izinleri yalıtılmış alanda engelleyebilirsiniz.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
