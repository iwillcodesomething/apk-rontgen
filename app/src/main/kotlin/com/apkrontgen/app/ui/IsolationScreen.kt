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
import com.apkrontgen.app.isolation.AreaPolicy
import com.apkrontgen.app.isolation.NetBlock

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
    val others = remember(refresh) { Isolation.otherProfiles(ctx) }
    val areaApps = remember(refresh, profile) { profile?.let { Isolation.listAreaApps(ctx, it) }.orEmpty() }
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
                        Text("APK Röntgen alanı hazır", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Bir APK'yi buraya göndermek için önce inceleyin, sonra raporun altındaki \"Yalıtılmış alana gönder\" düğmesine dokunun. " +
                                "Alandaki uygulamaları aşağıdan açabilirsiniz; izin, internet, dondurma ve silme ayarları \"Alanı yönet\" ekranındadır.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (areaApps.isEmpty()) Text("Alanda henüz uygulama yok.", style = MaterialTheme.typography.bodyMedium)
                        areaApps.forEach { app ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(app.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = {
                                    if (!Isolation.launchInArea(ctx, app, profile)) message = "${app.label} açılamadı; uygulama dondurulmuş veya alan kapalı olabilir."
                                }) { Text("Aç") }
                            }
                        }
                        Button(onClick = { if (!Isolation.openIsolatedApp(ctx, profile)) message = "Alan açılamadı. Alan kapalıysa önce açın." },
                            modifier = Modifier.fillMaxWidth()) { Text("Alanı yönet") }
                        OutlinedButton(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth()) { Text("Listeyi yenile") }
                    } else {
                        Text("APK Röntgen alanı henüz yok", style = MaterialTheme.typography.titleMedium)
                        if (canProvision) {
                            Text(
                                "APK Röntgen kendi alanını kurar ve tamamen kendisi yönetir. Android bunu iş profili altyapısıyla yaptığı için kurulumda " +
                                    "\"iş profili\" ifadesini görürsünüz; hiçbir şirket veya sunucu dahil değildir, APK Röntgen'in internet izni yoktur.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(onClick = { provision.launch(Isolation.provisioningIntent(ctx)) }, modifier = Modifier.fillMaxWidth()) {
                                Text("APK Röntgen alanını kur")
                            }
                        } else {
                            Text(
                                if (Isolation.OtherProfileKind.WORK in others)
                                    "Bu cihazda zaten başka bir iş profili var (ör. şirket hesabı veya Shelter, Island gibi bir uygulama). " +
                                        "Android her cihazda yalnızca bir iş profiline izin verdiği için APK Röntgen alanı kurulamıyor. " +
                                        "Kurmak için önce o profili kaldırmanız gerekir; kaldırmak içindeki uygulamaları ve verileri siler. " +
                                        "Ayarlar'da \"iş profili\" diye aratarak bulabilirsiniz."
                                else "Bu cihaz şu an yeni bir alan kurulmasına izin vermiyor (ör. yönetici kısıtı, misafir kullanıcı veya cihazda boş yer yok).",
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
        if (Isolation.OtherProfileKind.PRIVATE_SPACE in others) item {
            Text(
                "Not: Android'in \"Özel alan\" özelliği açık. Bu ayrı bir alandır ve APK Röntgen alanını etkilemez.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (hasSecureFolder && profile == null && !canProvision) item {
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
    var restrictions by remember { mutableStateOf(emptyList<String>()) }
    var screenBlocked by remember { mutableStateOf(false) }
    var cameraOff by remember { mutableStateOf(false) }
    var blockedNet by remember { mutableStateOf(emptySet<String>()) }
    val vpnConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { NetBlock.refresh(ctx); refresh++ }
    LaunchedEffect(refresh) {
        AreaPolicy.hardenOnce(ctx)
        restrictions = AreaPolicy.activeRestrictions(ctx)
        screenBlocked = AreaPolicy.isScreenCaptureBlocked(ctx)
        cameraOff = AreaPolicy.isCameraOff(ctx)
        blockedNet = NetBlock.blockedPackages(ctx)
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
                    SwitchRow("Ekran görüntüsünü engelle", "Bu alandaki uygulamaların ekranı görüntülenemez ve kaydedilemez.", screenBlocked) { on ->
                        if (AreaPolicy.setScreenCaptureBlocked(ctx, on)) screenBlocked = on
                    }
                    SwitchRow("Kamerayı kapat", "Bu alandaki hiçbir uygulama kamerayı kullanamaz. Mikrofonu uygulama başına \"İzinler\"den engelleyin.", cameraOff) { on ->
                        if (AreaPolicy.setCameraOff(ctx, on)) cameraOff = on
                    }
                    if (restrictions.isNotEmpty()) {
                        Text("Her zaman açık kısıtlar:", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                        restrictions.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        Text("• Bu alandaki uygulamalar erişilebilirlik hizmeti veya klavye olarak çalışamaz", style = MaterialTheme.typography.bodySmall)
                    }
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
                    SwitchRow(
                        "İnternetsiz çalıştır",
                        if (app.packageName in blockedNet) "İnternete çıkamaz (yerel VPN trafiğini keser)." else null,
                        app.packageName in blockedNet,
                    ) { on ->
                        NetBlock.set(ctx, app.packageName, on)?.let { vpnConsent.launch(it) }
                        refresh++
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
