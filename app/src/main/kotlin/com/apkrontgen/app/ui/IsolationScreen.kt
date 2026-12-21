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
import com.apkrontgen.core.i18n.t

/** Yalıtılmış alan ekranı: kişisel profilde kurulum/açma, profilin içinde yönetim. */
@Composable
fun IsolationScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val inside = remember { Isolation.isInsideIsolatedProfile(ctx) }
    Scaffold(topBar = { BackTopBar(t("Yalıtılmış alan", "Isolated space"), onBack) }) { pad ->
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
        message = if (r.resultCode == android.app.Activity.RESULT_OK) t("Yalıtılmış alan kuruldu.", "Isolated space set up.") else t("Kurulum tamamlanmadı.", "Setup wasn't completed.")
    }
    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(
                t("Yalıtılmış alan, telefonunuzun içinde ayrı bir bölmedir (Android iş profili). Buraya kurulan uygulama kişisel " +
                    "fotoğraflarınızı, rehberinizi, dosyalarınızı ve diğer uygulamalarınızı göremez; tek dokunuşla dondurulabilir " +
                    "veya bölmeyle birlikte tamamen silinebilir.", "The isolated space is a separate compartment inside your phone (an Android work profile). An app installed here can't see your personal photos, contacts, files or other apps; it can be frozen with one tap or deleted completely together with the compartment."),
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp),
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (profile != null) {
                        Text(t("APK Röntgen alanı hazır", "APK Röntgen space is ready"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            t("Bir APK'yi buraya göndermek için önce inceleyin, sonra raporun altındaki \"Yalıtılmış alana gönder\" düğmesine dokunun. " +
                                "Alandaki uygulamaları aşağıdan açabilirsiniz; izin, internet, dondurma ve silme ayarları \"Alanı yönet\" ekranındadır.", "To send an APK here, check it first, then tap \"Send to isolated space\" at the bottom of the report. You can open the apps in the space below; permission, internet, freeze and delete settings are on the \"Manage space\" screen."),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (areaApps.isEmpty()) Text(t("Alanda henüz uygulama yok.", "No apps in the space yet."), style = MaterialTheme.typography.bodyMedium)
                        areaApps.forEach { app ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(app.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = {
                                    if (!Isolation.launchInArea(ctx, app, profile)) message = t("${app.label} açılamadı; uygulama dondurulmuş veya alan kapalı olabilir.", "Couldn't open ${app.label}; the app may be frozen or the space may be turned off.")
                                }) { Text(t("Aç", "Open")) }
                            }
                        }
                        Button(onClick = { if (!Isolation.openIsolatedApp(ctx, profile)) message = t("Alan açılamadı. Alan kapalıysa önce açın.", "Couldn't open the space. If it's turned off, turn it on first.") },
                            modifier = Modifier.fillMaxWidth()) { Text(t("Alanı yönet", "Manage space")) }
                        OutlinedButton(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth()) { Text(t("Listeyi yenile", "Refresh list")) }
                    } else {
                        Text(t("APK Röntgen alanı henüz yok", "No APK Röntgen space yet"), style = MaterialTheme.typography.titleMedium)
                        if (canProvision) {
                            Text(
                                t("APK Röntgen kendi alanını kurar ve tamamen kendisi yönetir. Android bunu iş profili altyapısıyla yaptığı için kurulumda " +
                                    "\"iş profili\" ifadesini görürsünüz; hiçbir şirket veya sunucu dahil değildir, APK Röntgen'in internet izni yoktur.", "APK Röntgen sets up its own space and manages it entirely by itself. Android does this with its work profile system, so you'll see the words \"work profile\" during setup; no company or server is involved, and APK Röntgen has no internet permission."),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(onClick = { provision.launch(Isolation.provisioningIntent(ctx)) }, modifier = Modifier.fillMaxWidth()) {
                                Text(t("APK Röntgen alanını kur", "Set up APK Röntgen space"))
                            }
                        } else {
                            Text(
                                if (Isolation.OtherProfileKind.WORK in others)
                                    t("Bu cihazda zaten başka bir iş profili var (ör. şirket hesabı veya Shelter, Island gibi bir uygulama). " +
                                        "Android her cihazda yalnızca bir iş profiline izin verdiği için APK Röntgen alanı kurulamıyor. " +
                                        "Kurmak için önce o profili kaldırmanız gerekir; kaldırmak içindeki uygulamaları ve verileri siler. " +
                                        "Ayarlar'da \"iş profili\" diye aratarak bulabilirsiniz.", "This device already has another work profile (e.g. a company account or an app like Shelter or Island). Android allows only one work profile per device, so the APK Röntgen space can't be set up. To set it up you'd first need to remove that profile; removing it deletes the apps and data inside. You can find it by searching Settings for \"work profile\".")
                                else t("Bu cihaz şu an yeni bir alan kurulmasına izin vermiyor (ör. yönetici kısıtı, misafir kullanıcı veya cihazda boş yer yok).", "This device doesn't allow setting up a new space right now (e.g. an admin restriction, a guest user, or no free storage)."),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    if (!BuildConfig.FULL_ISOLATION) Text(
                        t("Bu sürümde kurulum adım adım yapılır: APK yalıtılmış alanın İndirilenler klasörüne aktarılır, siz oradan açarsınız.", "In this version, installing is done step by step: the APK is copied to the isolated space's Downloads folder, and you open it from there."),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        if (Isolation.OtherProfileKind.PRIVATE_SPACE in others) item {
            Text(
                t("Not: Android'in \"Özel alan\" özelliği açık. Bu ayrı bir alandır ve APK Röntgen alanını etkilemez.", "Note: Android's \"Private space\" feature is on. It's a separate space and doesn't affect the APK Röntgen space."),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (hasSecureFolder && profile == null && !canProvision) item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(t("Alternatif: Samsung Güvenli Klasör", "Alternative: Samsung Secure Folder"), style = MaterialTheme.typography.titleMedium)
                    Text(t("Güvenli Klasör de aynı Android altyapısını kullanır.", "Secure Folder uses the same Android system."), style = MaterialTheme.typography.bodySmall)
                    Text(t("1. Dosyalarım'da APK'ye uzun basın > Diğer > \"Güvenli Klasöre taşı\".", "1. In My Files, long-press the APK > More > \"Move to Secure Folder\"."), style = MaterialTheme.typography.bodySmall)
                    Text(t("2. Güvenli Klasör'ü açın, içindeki Dosyalarım'dan APK'ye dokunup kurun.", "2. Open Secure Folder, then tap the APK in My Files inside it to install."), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { if (!Isolation.openSecureFolder(ctx)) message = t("Güvenli Klasör açılamadı.", "Couldn't open Secure Folder.") },
                        modifier = Modifier.fillMaxWidth()) { Text(t("Güvenli Klasör'ü aç", "Open Secure Folder")) }
                }
            }
        }
        item {
            Text(
                t("Sınırlar: yalıtılmış alan aynı telefonu ve internet bağlantısını kullanır. Oradaki uygulama o alanın içinde izin " +
                    "isteyebilir ve o alandaki verilere erişebilir. Sanal makine kadar kapalı değildir, ama Android'in sunduğu en sağlam yalıtımdır.", "Limits: the isolated space uses the same phone and internet connection. An app there can ask for permissions inside that space and can access the data in that space. It isn't as sealed off as a virtual machine, but it's the strongest isolation Android offers."),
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
                t("Burası yalıtılmış alan. Buradaki uygulamalar kişisel alanınızı göremez. Dondurulan uygulama çalışamaz ve görünmez; " +
                    "verileri silinmez, istediğiniz zaman çözebilirsiniz.", "This is the isolated space. Apps here can't see your personal space. A frozen app can't run and is hidden; its data isn't deleted, and you can unfreeze it any time."),
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp),
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(t("Alan geneli koruma", "Space-wide protection"), style = MaterialTheme.typography.titleSmall)
                    SwitchRow(
                        t("Başka uygulama kurmayı engelle", "Block installing other apps"),
                        t("Buradaki uygulamalar internetten indirdikleri APK'leri kurduramaz. APK Röntgen kendi kurulumlarında geçici olarak açar.", "Apps here can't install APKs they download from the internet. APK Röntgen turns this off briefly for its own installs.") +
                            if (!BuildConfig.FULL_ISOLATION) t(" Açıkken İndirilenler'den elle kurulum için APK Röntgen'in aktarma ekranını kullanın.", " While it's on, use APK Röntgen's transfer screen to install manually from Downloads.") else "",
                        installBlocked,
                    ) { on -> if (PermissionPolicy.setInstallBlocked(ctx, on)) installBlocked = on }
                    SwitchRow(
                        t("Yeni izin isteklerini otomatik reddet", "Auto-deny new permission requests"),
                        t("Buradaki hiçbir uygulamaya soru sorulmadan yeni izin verilmez. Kamera, konum gibi izinleri isteyen özellikler çalışmaz.", "No app here gets a new permission; requests are refused without asking. Features that need permissions like camera or location won't work."),
                        autoDeny,
                    ) { on -> if (PermissionPolicy.setAutoDeny(ctx, on)) autoDeny = on }
                    SwitchRow(t("Ekran görüntüsünü engelle", "Block screenshots"), t("Bu alandaki uygulamaların ekranı görüntülenemez ve kaydedilemez.", "Screens of apps in this space can't be captured or recorded."), screenBlocked) { on ->
                        if (AreaPolicy.setScreenCaptureBlocked(ctx, on)) screenBlocked = on
                    }
                    SwitchRow(t("Kamerayı kapat", "Turn off camera"), t("Bu alandaki hiçbir uygulama kamerayı kullanamaz. Mikrofonu uygulama başına \"İzinler\"den engelleyin.", "No app in this space can use the camera. Block the microphone per app under \"Permissions\"."), cameraOff) { on ->
                        if (AreaPolicy.setCameraOff(ctx, on)) cameraOff = on
                    }
                    if (restrictions.isNotEmpty()) {
                        Text(t("Her zaman açık kısıtlar:", "Always-on restrictions:"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                        restrictions.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        Text(t("• Bu alandaki uygulamalar erişilebilirlik hizmeti veya klavye olarak çalışamaz", "• Apps in this space can't act as an accessibility service or keyboard"), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (apps.isEmpty()) item { Text(t("Yalıtılmış alanda henüz uygulama yok.", "No apps in the isolated space yet."), style = MaterialTheme.typography.bodyMedium) }
        items(apps, key = { it.packageName }) { app ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(app.label + if (app.frozen) t(" (donduruldu)", " (frozen)") else "", style = MaterialTheme.typography.titleSmall)
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        OutlinedButton(onClick = { Isolation.setFrozen(ctx, app.packageName, !app.frozen); refresh++ }) {
                            Text(if (app.frozen) t("Çöz", "Unfreeze") else t("Dondur", "Freeze"))
                        }
                        OutlinedButton(onClick = {
                            if (app.frozen) Isolation.setFrozen(ctx, app.packageName, false)
                            runCatching { ctx.startActivity(Isolation.uninstallIntent(app.packageName)) }
                            refresh++
                        }) { Text(t("Kaldır", "Uninstall")) }
                        OutlinedButton(onClick = { expanded = if (expanded == app.packageName) null else app.packageName }) { Text(t("İzinler", "Permissions")) }
                    }
                    if (NetBlock.AVAILABLE) SwitchRow(
                        t("İnternetsiz çalıştır", "Run without internet"),
                        if (app.packageName in blockedNet) t("İnternete çıkamaz (yerel VPN trafiğini keser).", "Can't reach the internet (a local VPN cuts its traffic).") else null,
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
                OutlinedButton(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth()) { Text(t("Listeyi yenile", "Refresh list")) }
                Button(onClick = { confirmWipe = true }, modifier = Modifier.fillMaxWidth()) { Text(t("Yalıtılmış alanı tamamen sil", "Delete the isolated space completely")) }
            }
        }
    }
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text(t("Yalıtılmış alan silinsin mi?", "Delete the isolated space?")) },
            text = { Text(t("Bu alandaki tüm uygulamalar ve verileri kalıcı olarak silinir. Kişisel alanınız etkilenmez.", "All apps in this space and their data are permanently deleted. Your personal space is not affected.")) },
            confirmButton = { TextButton(onClick = { confirmWipe = false; Isolation.removeIsolatedProfile(ctx) }) { Text(t("Sil", "Delete")) } },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text(t("Vazgeç", "Cancel")) } },
        )
    }
}

@Composable
private fun AppPermissions(pkg: String) {
    val ctx = LocalContext.current
    val perms = remember(pkg) { PermissionPolicy.requestedRuntimePermissions(ctx, pkg) }
    var tick by remember { mutableIntStateOf(0) }
    Column(Modifier.padding(top = 8.dp)) {
        if (perms.isEmpty()) Text(t("Bu uygulama engellenebilecek bir izin istemiyor.", "This app doesn't ask for any permission that can be blocked."), style = MaterialTheme.typography.bodySmall)
        perms.forEach { perm ->
            val denied = remember(tick, perm) { PermissionPolicy.isDenied(ctx, pkg, perm) }
            SwitchRow(t("Engelle: ", "Block: ") + PermissionPolicy.label(perm), null, denied) { on ->
                PermissionPolicy.toggle(ctx, pkg, perm, on); tick++
            }
        }
        Text(
            t("Engellenen izin bu uygulamaya burada verilemez. Reklam kimliği ve internet gibi normal izinler bu yolla engellenemez.", "A blocked permission can't be granted to this app here. Normal permissions like the advertising ID and internet can't be blocked this way."),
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
