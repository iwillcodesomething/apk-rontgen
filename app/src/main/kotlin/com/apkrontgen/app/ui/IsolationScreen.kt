package com.apkrontgen.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.apkrontgen.app.BuildConfig
import com.apkrontgen.app.isolation.Isolation
import com.apkrontgen.app.isolation.PermissionPolicy

/** Yalıtılmış alan ekranı: kişisel profilde kurulum/açma, profilin içinde yönetim. */
@Composable
fun IsolationScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val inside = remember { Isolation.isInsideIsolatedProfile(ctx) }
    Scaffold(topBar = { BackTopBar("Yalıtılmış alan", onBack) }) { pad ->
        if (inside) InsideProfile(Modifier.padding(pad)) else PersonalSide(Modifier.padding(pad))
    }
}

@Composable
private fun PersonalSide(modifier: Modifier) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val profile = remember(refresh) { Isolation.isolatedProfile(ctx) }
    val canProvision = remember(refresh) { Isolation.canProvision(ctx) }
    val hasSecureFolder = remember { Isolation.hasSecureFolder(ctx) }
    val provision = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        refresh++
        message = if (r.resultCode == android.app.Activity.RESULT_OK) "Yalıtılmış alan kuruldu." else "Kurulum tamamlanmadı."
    }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(
                "Yalıtılmış alan, telefonunuzun içinde ayrı bir bölmedir (Android iş profili). Buraya kurulan uygulama kişisel " +
                    "fotoğraflarınızı, rehberinizi, dosyalarınızı ve diğer uygulamalarınızı göremez; tek dokunuşla dondurulabilir " +
                    "veya bölmeyle birlikte tamamen silinebilir.",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp),
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (profile != null) {
                        Text("Yalıtılmış alan hazır", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Bir APK'yi oraya göndermek için önce inceleyin, sonra raporun altındaki \"Yalıtılmış alana gönder\" düğmesine dokunun. " +
                                "Kurulu uygulamaları dondurmak veya silmek için yalıtılmış alandaki APK Röntgen'i açın (simgesinde çanta işareti vardır).",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = { if (!Isolation.openIsolatedApp(ctx, profile)) message = "Yalıtılmış alan açılamadı. Bölme kapalıysa önce açın." },
                            modifier = Modifier.fillMaxWidth()) { Text("Yalıtılmış alanı yönet") }
                    } else {
                        Text("Yalıtılmış alan henüz yok", style = MaterialTheme.typography.titleMedium)
                        if (canProvision) {
                            Text(
                                "Kurulumda Android bir \"iş profili\" oluşturduğunu söyleyecek. Bu profili APK Röntgen yönetir; hiçbir şirket " +
                                    "veya sunucu dahil değildir, uygulamanın internet izni yoktur.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(onClick = { provision.launch(Isolation.provisioningIntent(ctx)) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Yalıtılmış alanı kur")
                            }
                        } else {
                            Text(
                                "Bu telefonda yeni bir iş profili kurulamıyor. Genellikle zaten bir iş profili (ör. şirket hesabı, başka bir " +
                                    "yalıtım uygulaması) olduğu için olur. Aşağıdaki Güvenli Klasör seçeneğini kullanabilirsiniz.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    if (!BuildConfig.FULL_ISOLATION) Text(
                        "Bu sürümde kurulum adım adım yapılır: APK yalıtılmış alanın İndirilenler klasörüne aktarılır, siz oradan açarsınız.",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        if (hasSecureFolder) item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Alternatif: Samsung Güvenli Klasör", style = MaterialTheme.typography.titleMedium)
                    Text("Güvenli Klasör de aynı Android altyapısını kullanır.", style = MaterialTheme.typography.bodySmall)
                    Text("1. Dosyalarım'da APK'ye uzun basın > Diğer > \"Güvenli Klasöre taşı\".", style = MaterialTheme.typography.bodySmall)
                    Text("2. Güvenli Klasör'ü açın, içindeki Dosyalarım'dan APK'ye dokunup kurun.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { if (!Isolation.openSecureFolder(ctx)) message = "Güvenli Klasör açılamadı." },
                        modifier = Modifier.fillMaxWidth()) { Text("Güvenli Klasör'ü aç") }
                }
            }
        }
        item {
            Text(
                "Sınırlar: yalıtılmış alan aynı telefonu ve internet bağlantısını kullanır. Oradaki uygulama o alanın içinde izin " +
                    "isteyebilir ve o alandaki verilere erişebilir. Sanal makine kadar kapalı değildir, ama Android'in sunduğu en sağlam yalıtımdır.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        message?.let { item { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) } }
    }
}

@Composable
private fun InsideProfile(modifier: Modifier) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    var apps by remember { mutableStateOf(emptyList<Isolation.IsolatedApp>()) }
    var confirmWipe by remember { mutableStateOf(false) }
    var installBlocked by remember { mutableStateOf(false) }
    var autoDeny by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(refresh) {
        // Bekleyen izin engellerini kurulu uygulamalara uygula; kurulum engeli tercihini geri koy.
        PermissionPolicy.applyAll(ctx)
        if (PermissionPolicy.installBlockWanted(ctx, BuildConfig.FULL_ISOLATION) && !PermissionPolicy.isInstallBlocked(ctx))
            PermissionPolicy.setInstallBlocked(ctx, true, remember = false)
        installBlocked = PermissionPolicy.isInstallBlocked(ctx)
        autoDeny = PermissionPolicy.isAutoDeny(ctx)
        apps = Isolation.listIsolatedApps(ctx)
    }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                "Burası yalıtılmış alan. Buradaki uygulamalar kişisel alanınızı göremez. Dondurulan uygulama çalışamaz ve görünmez; " +
                    "verileri silinmez, istediğiniz zaman çözebilirsiniz.",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp),
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Alan geneli koruma", style = MaterialTheme.typography.titleSmall)
                    SwitchRow(
                        "Başka uygulama kurmayı engelle",
                        "Buradaki uygulamalar internetten indirdikleri APK'leri kurduramaz. APK Röntgen kendi kurulumlarında geçici olarak açar." +
                            if (!BuildConfig.FULL_ISOLATION) " Açıkken İndirilenler'den elle kurulum için APK Röntgen'in aktarma ekranını kullanın." else "",
                        installBlocked,
                    ) { on -> if (PermissionPolicy.setInstallBlocked(ctx, on)) installBlocked = on }
                    SwitchRow(
                        "Yeni izin isteklerini otomatik reddet",
                        "Buradaki hiçbir uygulamaya soru sorulmadan yeni izin verilmez. Kamera, konum gibi izinleri isteyen özellikler çalışmaz.",
                        autoDeny,
                    ) { on -> if (PermissionPolicy.setAutoDeny(ctx, on)) autoDeny = on }
                }
            }
        }
        if (apps.isEmpty()) item { Text("Yalıtılmış alanda henüz uygulama yok.", style = MaterialTheme.typography.bodyMedium) }
        items(apps, key = { it.packageName }) { app ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(app.label + if (app.frozen) " (donduruldu)" else "", style = MaterialTheme.typography.titleSmall)
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        OutlinedButton(onClick = { Isolation.setFrozen(ctx, app.packageName, !app.frozen); refresh++ }) {
                            Text(if (app.frozen) "Çöz" else "Dondur")
                        }
                        OutlinedButton(onClick = {
                            if (app.frozen) Isolation.setFrozen(ctx, app.packageName, false)
                            runCatching { ctx.startActivity(Isolation.uninstallIntent(app.packageName)) }
                            refresh++
                        }) { Text("Kaldır") }
                        OutlinedButton(onClick = { expanded = if (expanded == app.packageName) null else app.packageName }) { Text("İzinler") }
                    }
                    if (expanded == app.packageName) AppPermissions(app.packageName)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 16.dp)) {
                OutlinedButton(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth()) { Text("Listeyi yenile") }
                Button(onClick = { confirmWipe = true }, modifier = Modifier.fillMaxWidth()) { Text("Yalıtılmış alanı tamamen sil") }
            }
        }
    }
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Yalıtılmış alan silinsin mi?") },
            text = { Text("Bu alandaki tüm uygulamalar ve verileri kalıcı olarak silinir. Kişisel alanınız etkilenmez.") },
            confirmButton = { TextButton(onClick = { confirmWipe = false; Isolation.removeIsolatedProfile(ctx) }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun AppPermissions(pkg: String) {
    val ctx = LocalContext.current
    val perms = remember(pkg) { PermissionPolicy.requestedRuntimePermissions(ctx, pkg) }
    var tick by remember { mutableIntStateOf(0) }
    Column(Modifier.padding(top = 8.dp)) {
        if (perms.isEmpty()) Text("Bu uygulama engellenebilecek bir izin istemiyor.", style = MaterialTheme.typography.bodySmall)
        perms.forEach { perm ->
            val denied = remember(tick, perm) { PermissionPolicy.isDenied(ctx, pkg, perm) }
            SwitchRow("Engelle: " + PermissionPolicy.label(perm), null, denied) { on ->
                PermissionPolicy.toggle(ctx, pkg, perm, on); tick++
            }
        }
        Text(
            "Engellenen izin bu uygulamaya burada verilemez. Reklam kimliği ve internet gibi normal izinler bu yolla engellenemez.",
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun SwitchRow(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
