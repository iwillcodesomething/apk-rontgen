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
import com.apkrontgen.app.isolation.NetBlock
import com.apkrontgen.app.isolation.PermissionPolicy
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.RiskLevel
import com.apkrontgen.core.i18n.t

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
    var noInternet by remember(report) { mutableStateOf(NetBlock.AVAILABLE && (report.level == RiskLevel.HIGH || report.level == RiskLevel.VERY_HIGH)) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t("Yalıtılmış alanda dene", "Try it in the isolated space"), style = MaterialTheme.typography.titleSmall)
            Text(
                t("Kişisel alanınıza kurmak yerine bu APK'yi yalıtılmış alana gönderebilirsiniz. Oradaki uygulama kişisel verilerinizi göremez.", "Instead of installing it in your personal space, you can send this APK to the isolated space. An app there can't see your personal data."),
                style = MaterialTheme.typography.bodySmall,
            )
            if (suggestions.isNotEmpty()) {
                Text(t("Orada şu izinleri engelle (APK değişmez):", "Block these permissions there (the APK is not changed):"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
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
                    t("Engellenen izin o uygulamaya orada hiç verilemez; uygulama isterse Android reddeder. Bu izne dayanan özellikler çalışmaz.", "A blocked permission can never be granted to that app there; if the app asks, Android refuses. Features that need it won't work."),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (NetBlock.AVAILABLE) Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = noInternet, onCheckedChange = { noInternet = it })
                Column {
                    Text(t("İnternetsiz çalıştır", "Run without internet"), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        t("Uygulama yalıtılmış alanda internete hiç çıkamaz (reklam, takip, uzaktan güncelleme, sunucu bağlantıları kesilir). " +
                            "İnternet isteyen özellikleri çalışmaz; istediğinizde alandan açabilirsiniz.", "The app can't reach the internet at all in the isolated space (ads, tracking, remote updates and server connections are cut off). Features that need the internet won't work; you can turn it back on in the space whenever you like."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (notBlockable.isNotEmpty()) Text(
                t("Bu yolla engellenemeyenler: ", "Can't be blocked this way: ") + notBlockable.joinToString { it.substringAfterLast('.') } +
                    t(". Başka uygulama kurma yetkisi yalıtılmış alanda ayrıca kapatılabilir.", ". Permission to install other apps can be turned off separately in the isolated space."),
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = { onIsolate(checked.filterValues { it }.keys.toList(), noInternet) }, modifier = Modifier.fillMaxWidth()) {
                Text(t("Yalıtılmış alana gönder", "Send to isolated space"))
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
            Text(t("Daha güvenli bir kopya", "A safer copy"), style = MaterialTheme.typography.titleSmall)
            if (onSafeCopy != null) {
                Text(
                    t("Bulunan riskli izinleri ve takipçi bileşenlerini ayıklayıp yeniden imzalanmış bir kopya üretir, sonra kopyayı yeniden tarar. " +
                        "Uygulamanın kodu değişmez; tamamen güvenli hâle gelmez.", "Removes the risky permissions and tracker components it found, makes a re-signed copy, then scans the copy again. The app's code is not changed; it does not become completely safe."),
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(onClick = onSafeCopy, modifier = Modifier.fillMaxWidth()) { Text(t("Temizlenmiş kopya hazırla", "Make a cleaned copy")) }
            } else Text(
                t("Temizlenmiş kopya yalnızca APK Röntgen'in GitHub sürümünde var (Google Play, uygulamaların başka uygulamaları değiştirmesine izin vermiyor). " +
                    "Bu sürümde izinleri yalıtılmış alanda engelleyebilirsiniz.", "The cleaned copy is only in the GitHub version of APK Röntgen (Google Play doesn't allow apps to modify other apps). In this version you can block permissions in the isolated space."),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
