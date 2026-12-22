package com.apkrontgen.app.guard

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.apkrontgen.app.ui.BackTopBar
import com.apkrontgen.core.i18n.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * V13: "Ana telefonda koruma" ekranı. İkinci profil gerekmez; şüpheli uygulama ana telefonda kalır ama
 * internet, izinler, arka planda çalışma ve askıya alma APK Röntgen'den yönetilir.
 */
@Composable
fun KorumaScreen(initialPackage: String?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var durum by remember { mutableStateOf(Kabuk.durum(ctx)) }
    var korunan by remember { mutableStateOf(Koruma.korunanlar(ctx)) }
    var mesaj by remember { mutableStateOf<String?>(null) }
    var ekle by remember { mutableStateOf(false) }
    var calisiyor by remember { mutableStateOf(false) }
    val vpnOnay = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        com.apkrontgen.app.isolation.NetBlock.refresh(ctx); refresh++
    }

    fun uygula(pkg: String, a: Koruma.Ayar) {
        calisiyor = true
        scope.launch {
            val r = Koruma.uygula(ctx, pkg, a)
            mesaj = (r.uygulanan.joinToString(", ").ifEmpty { t("değişiklik kaydedildi", "change saved") } +
                if (r.hatalar.isNotEmpty()) "\n" + t("Uygulanamayanlar: ", "Not applied: ") + r.hatalar.take(3).joinToString("; ") else "")
            r.vpnOnayi?.let { vpnOnay.launch(it) }
            calisiyor = false; refresh++
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { durum = Kabuk.durum(ctx); refresh++ }
    LaunchedEffect(refresh) {
        korunan = Koruma.korunanlar(ctx)
        durum = Kabuk.durum(ctx)
    }
    LaunchedEffect(Unit) {
        Koruma.yenidenUygula(ctx)
        refresh++
        // Rapordan "Bu uygulamayı koru" ile gelindiyse ve henüz korunmuyorsa varsayılan korumayı hemen başlat.
        if (initialPackage != null && Koruma.ayar(ctx, initialPackage) == null && Koruma.kurulu(ctx, initialPackage)) uygula(initialPackage, Koruma.Ayar())
    }

    var secili by remember { mutableStateOf(emptySet<String>()) }
    var onayKaldir by remember { mutableStateOf(false) }
    var geriAl by remember { mutableIntStateOf(Koruma.geriAlinabilir(ctx)) }
    LaunchedEffect(refresh) { geriAl = Koruma.geriAlinabilir(ctx); secili = secili.filter { it in korunan.keys }.toSet() }
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840

    if (onayKaldir) androidx.compose.material3.AlertDialog(
        onDismissRequest = { onayKaldir = false },
        title = { Text(t("Tüm korumalar kaldırılsın mı?", "Remove all protection?")) },
        text = { Text(t("${korunan.size} uygulamanın interneti, izinleri ve arka planı eski haline döner. \"Geri al\" ile aynı korumalar yeniden uygulanabilir.",
            "Internet, permissions and background for ${korunan.size} app(s) go back to normal. \"Undo\" applies the same protection again.")) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = {
            onayKaldir = false; calisiyor = true
            scope.launch { val n = Koruma.topluKaldir(ctx); mesaj = t("$n uygulamanın koruması kaldırıldı.", "Protection removed from $n app(s)."); calisiyor = false; refresh++ }
        }) { Text(t("Hepsini kaldır", "Remove all")) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { onayKaldir = false }) { Text(t("Vazgeç", "Cancel")) } },
    )

    val ust: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        item {
            Text(
                t("İkinci profil gerekmez. Şüpheli uygulama telefonunuzda kalır; internetini, izinlerini ve arka planda çalışmasını buradan kapatırsınız. Hepsi geri alınabilir.",
                    "No second profile needed. The suspicious app stays on your phone; you turn off its internet, permissions and background running here. Everything can be undone."),
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp),
            )
        }
        item { ShizukuCard(durum, onGrant = { Kabuk.izinIste { durum = Kabuk.durum(ctx) } }) }
        mesaj?.let { m -> item { Card(Modifier.fillMaxWidth()) { Text(m, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp)) } } }
        if (korunan.isNotEmpty() || geriAl > 0) item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(t("Toplu işlemler", "Bulk actions"), style = MaterialTheme.typography.titleSmall)
                    if (korunan.isNotEmpty()) Text(t("Uygulamaların yanındaki kutularla seçin.", "Select apps with the boxes next to them."), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        calisiyor = true
                        scope.launch { val n = Koruma.topluAskiya(ctx, secili); mesaj = t("$n uygulama askıya alındı.", "$n app(s) suspended."); secili = emptySet(); calisiyor = false; refresh++ }
                    }, enabled = !calisiyor && secili.isNotEmpty() && durum == Kabuk.Durum.HAZIR, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Seçilenleri askıya al (${secili.size})", "Suspend selected (${secili.size})"))
                    }
                    if (korunan.isNotEmpty()) OutlinedButton(onClick = { onayKaldir = true }, enabled = !calisiyor, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Tüm korumaları kaldır", "Remove all protection"))
                    }
                    if (geriAl > 0) Button(onClick = {
                        calisiyor = true
                        scope.launch { val (n, vpn) = Koruma.geriAl(ctx); vpn?.let { vpnOnay.launch(it) }; mesaj = t("$n uygulamanın koruması geri geldi.", "Protection restored for $n app(s)."); calisiyor = false; refresh++ }
                    }, enabled = !calisiyor, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Toplu kaldırmayı geri al ($geriAl uygulama)", "Undo bulk removal ($geriAl apps)"))
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = { ekle = !ekle }, modifier = Modifier.fillMaxWidth()) {
                Text(if (ekle) t("Listeyi kapat", "Close the list") else t("Kurulu bir uygulamayı koru", "Protect an installed app"))
            }
        }
        if (ekle) item { AppPicker(exclude = korunan.keys) { pkg -> ekle = false; uygula(pkg, Koruma.Ayar()) } }
    }
    val liste: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        if (korunan.isEmpty()) item {
            Text(t("Henüz korunan uygulama yok.", "No protected apps yet."), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        }
        items(korunan.entries.sortedBy { it.key }.toList(), key = { it.key }) { (pkg, a) ->
            AppCard(pkg, a, shizuku = durum == Kabuk.Durum.HAZIR, enabled = !calisiyor,
                selected = pkg in secili, onSelect = { v -> secili = if (v) secili + pkg else secili - pkg },
                onChange = { uygula(pkg, it) },
                onOpen = { scope.launch { if (!Koruma.ac(ctx, pkg)) mesaj = t("Uygulama açılamadı.", "Couldn't open the app."); refresh++ } },
                onRemove = { calisiyor = true; scope.launch { Koruma.kaldir(ctx, pkg).vpnOnayi?.let { vpnOnay.launch(it) }; mesaj = t("Koruma kaldırıldı: $pkg", "Protection removed: $pkg"); calisiyor = false; refresh++ } },
            )
        }
        item { Spacer(Modifier.padding(16.dp)) }
    }

    Scaffold(topBar = { BackTopBar(t("Ana telefonda koruma", "Protection on the main phone"), onBack) }) { pad ->
        // V20: tablette (geniş ekran) iki bölme: solda Shizuku ve toplu işlemler, sağda korunan uygulamalar.
        if (wide) Row(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LazyColumn(Modifier.weight(0.42f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), content = ust)
            LazyColumn(Modifier.weight(0.58f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), content = liste)
        } else Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 760.dp).fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ust(); liste()
            }
        }
    }
}

@Composable
private fun ShizukuCard(durum: Kabuk.Durum, onGrant: () -> Unit) {
    val ctx = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Shizuku: " + when (durum) {
                Kabuk.Durum.HAZIR -> t("hazır", "ready")
                Kabuk.Durum.IZIN_YOK -> t("izin gerekli", "permission needed")
                Kabuk.Durum.CALISMIYOR -> t("çalışmıyor", "not running")
                Kabuk.Durum.YUKLU_DEGIL -> t("yüklü değil", "not installed")
            }, style = MaterialTheme.typography.titleSmall)
            if (durum != Kabuk.Durum.HAZIR) Text(
                t("Shizuku olmadan yalnızca internet kesilir (yerel VPN). İzinleri kapatmak, arka planı engellemek ve askıya almak için Shizuku gerekir. Root gerekmez.",
                    "Without Shizuku only the internet is cut (local VPN). Shizuku is needed to turn off permissions, block background running and suspend. No root needed."),
                style = MaterialTheme.typography.bodySmall,
            )
            when (durum) {
                Kabuk.Durum.YUKLU_DEGIL -> {
                    Text(
                        t("1) Shizuku'yu Play Store'dan kurun. 2) Ayarlar > Telefon hakkında > Yazılım bilgileri > Yapım numarası'na 7 kez dokunun. " +
                            "3) Ayarlar > Geliştirici seçenekleri > Kablosuz hata ayıklama'yı açın. 4) Shizuku'yu açıp \"Kablosuz hata ayıklama ile başlat\" > \"Eşleştir\" adımlarını izleyin. " +
                            "5) Buraya dönüp izin verin. Telefon yeniden başlayınca yalnızca 4. adımı (Başlat) tekrarlayın.",
                            "1) Install Shizuku from the Play Store. 2) Settings > About phone > Software information > tap Build number 7 times. 3) Settings > Developer options > turn on Wireless debugging. 4) Open Shizuku and follow \"Start via Wireless debugging\" > \"Pair\". 5) Come back here and allow. After a restart, repeat only step 4 (Start)."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${Kabuk.SHIZUKU_PAKETI}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text(t("Shizuku'yu Play Store'da aç", "Open Shizuku in the Play Store")) }
                }
                Kabuk.Durum.CALISMIYOR -> {
                    Text(t("Telefon yeniden başladıysa Shizuku'yu açıp \"Başlat\"a dokunun (Kablosuz hata ayıklama açık olmalı).",
                        "If the phone restarted, open Shizuku and tap \"Start\" (Wireless debugging must be on)."), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        ctx.packageManager.getLaunchIntentForPackage(Kabuk.SHIZUKU_PAKETI)?.let { runCatching { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                    }) { Text(t("Shizuku'yu aç", "Open Shizuku")) }
                }
                Kabuk.Durum.IZIN_YOK -> Button(onClick = onGrant) { Text(t("APK Röntgen'e Shizuku izni ver", "Give APK Röntgen Shizuku permission")) }
                Kabuk.Durum.HAZIR -> Text(t("Korunan uygulamaların internet kuralı, telefon yeniden başladıktan sonra APK Röntgen açılınca yeniden uygulanır.",
                    "After a restart, the internet rule for protected apps is applied again when you open APK Röntgen."), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun AppCard(pkg: String, a: Koruma.Ayar, shizuku: Boolean, enabled: Boolean, selected: Boolean, onSelect: (Boolean) -> Unit, onChange: (Koruma.Ayar) -> Unit, onOpen: () -> Unit, onRemove: () -> Unit) {
    val ctx = LocalContext.current
    val label = remember(pkg) { runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg) }
    val installed = remember(pkg) { Koruma.kurulu(ctx, pkg) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                androidx.compose.material3.Checkbox(checked = selected, onCheckedChange = onSelect, enabled = enabled)
            }
            Text(pkg + if (!installed) t(" · kurulu değil", " · not installed") else "", style = MaterialTheme.typography.bodySmall)
            Toggle(t("İnternet kapalı", "Internet off"), a.internet, enabled) { onChange(a.copy(internet = it)) }
            Toggle(t("İzinler kapalı (kamera, mikrofon, konum, rehber, SMS, pano…)", "Permissions off (camera, mic, location, contacts, SMS, clipboard…)"), a.izinler, enabled && shizuku) { onChange(a.copy(izinler = it)) }
            Toggle(t("Arka planda çalışamaz", "Can't run in the background"), a.arkaPlan, enabled && shizuku) { onChange(a.copy(arkaPlan = it)) }
            Toggle(t("Askıda (siz açana kadar çalışmaz)", "Suspended (won't run until you open it)"), a.askida, enabled && shizuku) { onChange(a.copy(askida = it)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpen, enabled = enabled && installed) { Text(t("Aç", "Open")) }
                OutlinedButton(onClick = onRemove, enabled = enabled) { Text(t("Korumayı kaldır", "Remove protection")) }
            }
        }
    }
}

@Composable
private fun Toggle(title: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun AppPicker(exclude: Set<String>, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    var q by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.getInstalledApplications(0).asSequence()
                .filter { it.packageName != ctx.packageName && (it.flags and ApplicationInfo.FLAG_SYSTEM == 0 || it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0) }
                .map { it.packageName to runCatching { pm.getApplicationLabel(it).toString() }.getOrDefault(it.packageName) }
                .sortedBy { it.second.lowercase() }.toList()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(q, { q = it }, label = { Text(t("Ara", "Search")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        apps.filter { (p, l) -> p !in exclude && (q.isBlank() || l.contains(q, true) || p.contains(q, true)) }.take(60).forEach { (p, l) ->
            Column(Modifier.fillMaxWidth().clickable { onPick(p) }.padding(vertical = 8.dp)) {
                Text(l, style = MaterialTheme.typography.bodyMedium)
                Text(p, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
