package com.apkrontgen.app.isolation

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.apkrontgen.app.BuildConfig
import com.apkrontgen.app.ui.theme.ApkRontgenTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.apkrontgen.core.i18n.t

/**
 * Yalıtılmış alanın (iş profili) içinde çalışır: kişisel profildeki APK Röntgen'in gönderdiği APK'yi alır.
 *  - GitHub sürümü: t("Yalıtılmış alana kur", "Install in isolated space") ile doğrudan kurar (Android onay ister).
 *  - Play sürümü: APK'yi bu alanın İndirilenler klasörüne kaydeder ve adım adım yönlendirir.
 * Kurulum her zaman kullanıcının onayıyla, Android'in kendi kurulum ekranından yapılır.
 */
class ReceiveApkActivity : ComponentActivity() {
    private var status by mutableStateOf<String?>(null)
    private var saved by mutableStateOf(false)
    private var installing by mutableStateOf(false)
    private var apkUri: Uri? = null
    private var apkTitle: String = "uygulama.apk"
    private var inside = false
    private var denyList: List<String> = emptyList()
    private var liftedInstallBlock = false
    private var noInternet = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        inside = Isolation.isInsideIsolatedProfile(this)
        apkUri = intent?.data
        apkTitle = intent?.getStringExtra(Intent.EXTRA_TITLE) ?: "uygulama.apk"
        val pkg = intent?.getStringExtra(PermissionPolicy.EXTRA_PACKAGE)
        denyList = intent?.getStringArrayExtra(PermissionPolicy.EXTRA_DENY)?.toList().orEmpty()
        // Katman 1: kurulunca uygulanacak izin engellerini bu alanda sakla (APK değişmez).
        if (inside && pkg != null && denyList.isNotEmpty()) PermissionPolicy.savePending(this, pkg, denyList)
        noInternet = intent?.getBooleanExtra(Isolation.EXTRA_NO_INTERNET, false) == true
        if (inside && pkg != null && noInternet) NetBlock.remember(this, pkg, true)
        when {
            !inside || apkUri == null -> status = t("Bu ekran yalnızca APK Röntgen'in yalıtılmış alanında çalışır.", "This screen only works inside APK Röntgen's isolated space.")
            BuildConfig.FULL_ISOLATION -> status =
                t("\"$apkTitle\" yalıtılmış alana geldi. Kurmak için aşağıdaki düğmeye dokunun; Android sizden onay isteyecek.", "\"$apkTitle\" has arrived in the isolated space. Tap the button below to install it; Android will ask you to confirm.")
            savedInstanceState == null -> saveForManualInstall()
        }
        setContent {
            ApkRontgenTheme {
                Scaffold { pad ->
                    Column(
                        Modifier.padding(pad).padding(24.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(t("Yalıtılmış alana kurulum", "Install in the isolated space"), style = MaterialTheme.typography.headlineSmall)
                        Text(status ?: t("Dosya alınıyor…", "Receiving the file…"), style = MaterialTheme.typography.bodyLarge)
                        if (inside && denyList.isNotEmpty()) Text(
                            t("Kurulunca bu alanda engellenecek izinler: ", "Permissions that will be blocked in this space after install: ") + denyList.joinToString { PermissionPolicy.label(it) } +
                                t(". Uygulama ilk açılışta bu izinleri isterse vermeyin; APK Röntgen bunları kalıcı olarak kapatır.", ". If the app asks for these on first launch, don't allow them; APK Röntgen turns them off permanently."),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (inside && noInternet) Text(
                            t("Bu uygulama internetsiz çalışacak: kurulunca APK Röntgen yerel bir VPN ile tüm trafiğini keser. " +
                                "Android bir kez VPN onayı isteyebilir.", "This app will run without internet: after install, APK Röntgen cuts all its traffic with a local VPN. Android may ask once for VPN permission."),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (BuildConfig.FULL_ISOLATION && inside && apkUri != null && !saved) {
                            Button(onClick = { installNow() }, enabled = !installing, modifier = Modifier.fillMaxWidth()) {
                                Text(t("Yalıtılmış alana kur", "Install in isolated space"))
                            }
                            Text(SCOPE_NOTE, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { saveForManualInstall() }, modifier = Modifier.fillMaxWidth()) {
                                Text(t("Bunun yerine İndirilenler'e kaydet", "Save to Downloads instead"))
                            }
                        }
                        if (saved) {
                            Text(t("Kurmak için:", "To install:"), style = MaterialTheme.typography.titleSmall)
                            Text(t("1. Aşağıdaki düğmeyle bu alanın İndirilenler klasörünü açın (simgesinde çanta işareti olan Dosyalar).", "1. Use the button below to open this space's Downloads folder (the Files app whose icon has a briefcase badge)."))
                            Text(t("2. \"APK Röntgen\" klasöründeki APK'ye dokunun. Android ilk seferde \"bilinmeyen uygulamaları yükle\" izni isteyebilir; bu izin yalnızca yalıtılmış alandaki Dosyalar uygulaması içindir.", "2. Tap the APK in the \"APK Röntgen\" folder. The first time, Android may ask for the \"Install unknown apps\" permission; it only applies to the Files app in the isolated space."))
                            Text(t("3. Android'in onay ekranında \"Yükle\"ye dokunun.", "3. Tap \"Install\" on Android's confirmation screen."))
                            if (liftedInstallBlock) Text(t("4. Kurulum bitince bu ekrana dönüp \"Kapat\"a dokunun; başka uygulama kurma engeli yeniden açılır.", "4. When the install is done, come back to this screen and tap \"Close\"; the block on installing other apps turns back on."))
                            Text(SCOPE_NOTE, style = MaterialTheme.typography.bodySmall)
                            Button(onClick = { openDownloads() }, modifier = Modifier.fillMaxWidth()) { Text(t("İndirilenler'i aç", "Open Downloads")) }
                        }
                        OutlinedButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text(t("Kapat", "Close")) }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (inside) {
            PermissionPolicy.applyAll(this)
            NetBlock.refresh(this)?.let { consent -> runCatching { startActivity(consent) } }
        }
    }

    override fun onDestroy() {
        // Elle kurulum için kaldırılan "başka uygulama kurma" engelini geri koy.
        if (isFinishing && liftedInstallBlock && !installing) PermissionPolicy.setInstallBlocked(this, true, remember = false)
        super.onDestroy()
    }

    private fun saveForManualInstall() {
        val uri = apkUri ?: return
        if (inside && PermissionPolicy.isInstallBlocked(this)) {
            // Dosyalar uygulamasının kurabilmesi için engeli bu ekran açıkken geçici olarak kaldır.
            liftedInstallBlock = PermissionPolicy.setInstallBlocked(this, false, remember = false)
        }
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { saveToDownloads(this@ReceiveApkActivity, uri, apkTitle) } }
            saved = r.isSuccess
            status = r.fold(
                { t("\"$it\" yalıtılmış alanın İndirilenler klasörüne kaydedildi.", "\"$it\" was saved to the isolated space's Downloads folder.") },
                { t("Dosya alınamadı: ${it.message}", "Couldn't receive the file: ${it.message}") },
            )
        }
    }

    private fun installNow() {
        val uri = apkUri ?: return
        // Alan genelindeki "başka uygulama kurma" engeli kurulum süresince kalkar; kurulum sonucu gelince
        // (InstallResultReceiver) veya bu ekran kapanınca geri konur.
        if (PermissionPolicy.isInstallBlocked(this)) liftedInstallBlock = PermissionPolicy.setInstallBlocked(this, false, remember = false)
        if (!ProfileInstaller.canInstall(this)) {
            status = t("İlk kurulum için yalıtılmış alandaki APK Röntgen'e \"bilinmeyen uygulamaları yükle\" izni verin, " +
                "sonra bu ekrana dönüp yeniden dokunun.", "For the first install, give APK Röntgen in the isolated space the \"Install unknown apps\" permission, then come back to this screen and tap again.")
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        installing = true
        status = t("Kurulum hazırlanıyor…", "Preparing the install…")
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ProfileInstaller.install(this@ReceiveApkActivity, uri, apkTitle) } }
            installing = false
            status = r.fold(
                { t("Android'in onay ekranında \"Yükle\"ye dokunun. Kurulum bitince bu ekranı kapatabilirsiniz.", "Tap \"Install\" on Android's confirmation screen. You can close this screen when the install is done.") },
                { t("Kurulum başlatılamadı: ${it.message}", "Couldn't start the install: ${it.message}") },
            )
        }
    }

    private fun openDownloads() {
        runCatching { startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { status = t("İndirilenler açılamadı; bu alandaki Dosyalar uygulamasını elle açın.", "Couldn't open Downloads; open the Files app in this space yourself.") }
    }

    companion object {
        private val SCOPE_NOTE get() =
            t("Kurulan uygulama yalnızca bu alanda çalışır: kişisel fotoğraflarınızı, rehberinizi ve diğer uygulamalarınızı göremez. " +
                "Aynı telefonu ve internet bağlantısını kullanır; bu alanın içinde izin isteyebilir, gereksiz izinleri vermeyin.", "The installed app runs only in this space: it can't see your personal photos, contacts or other apps. It uses the same phone and internet connection, and it can ask for permissions inside this space; don't grant ones it doesn't need.")

        /** Profilin İndirilenler/APK Röntgen klasörüne kaydeder; kaydedilen dosya adını döndürür. */
        fun saveToDownloads(ctx: Context, from: Uri, title: String): String {
            val name = title.replace(Regex("[\\\\/:*?\"<>|]"), "_").let { if (it.endsWith(".apk", true)) it else "$it.apk" }
            val input = ctx.contentResolver.openInputStream(from) ?: error(t("dosya açılamadı", "couldn't open the file"))
            input.use { inp ->
                if (Build.VERSION.SDK_INT >= 29) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, name)
                        put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/APK Röntgen")
                    }
                    val target = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error(t("kayıt oluşturulamadı", "couldn't create the entry"))
                    ctx.contentResolver.openOutputStream(target).use { out -> inp.copyTo(requireNotNull(out)) }
                } else {
                    // Android 8–9: izin gerektirmeyen uygulamaya özel klasör.
                    val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: error(t("depolama yok", "no storage"))
                    File(dir, name).outputStream().use { out -> inp.copyTo(out) }
                }
            }
            return name
        }
    }
}
