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

/**
 * Yalıtılmış alanın (iş profili) içinde çalışır: kişisel profildeki APK Röntgen'in gönderdiği APK'yi alır.
 *  - GitHub sürümü: "Yalıtılmış alana kur" ile doğrudan kurar (Android onay ister).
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
            !inside || apkUri == null -> status = "Bu ekran yalnızca APK Röntgen'in yalıtılmış alanında çalışır."
            BuildConfig.FULL_ISOLATION -> status =
                "\"$apkTitle\" yalıtılmış alana geldi. Kurmak için aşağıdaki düğmeye dokunun; Android sizden onay isteyecek."
            savedInstanceState == null -> saveForManualInstall()
        }
        setContent {
            ApkRontgenTheme {
                Scaffold { pad ->
                    Column(
                        Modifier.padding(pad).padding(24.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Yalıtılmış alana kurulum", style = MaterialTheme.typography.headlineSmall)
                        Text(status ?: "Dosya alınıyor…", style = MaterialTheme.typography.bodyLarge)
                        if (inside && denyList.isNotEmpty()) Text(
                            "Kurulunca bu alanda engellenecek izinler: " + denyList.joinToString { PermissionPolicy.label(it) } +
                                ". Uygulama ilk açılışta bu izinleri isterse vermeyin; APK Röntgen bunları kalıcı olarak kapatır.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (inside && noInternet) Text(
                            "Bu uygulama internetsiz çalışacak: kurulunca APK Röntgen yerel bir VPN ile tüm trafiğini keser. " +
                                "Android bir kez VPN onayı isteyebilir.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (BuildConfig.FULL_ISOLATION && inside && apkUri != null && !saved) {
                            Button(onClick = { installNow() }, enabled = !installing, modifier = Modifier.fillMaxWidth()) {
                                Text("Yalıtılmış alana kur")
                            }
                            Text(SCOPE_NOTE, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { saveForManualInstall() }, modifier = Modifier.fillMaxWidth()) {
                                Text("Bunun yerine İndirilenler'e kaydet")
                            }
                        }
                        if (saved) {
                            Text("Kurmak için:", style = MaterialTheme.typography.titleSmall)
                            Text("1. Aşağıdaki düğmeyle bu alanın İndirilenler klasörünü açın (simgesinde çanta işareti olan Dosyalar).")
                            Text("2. \"APK Röntgen\" klasöründeki APK'ye dokunun. Android ilk seferde \"bilinmeyen uygulamaları yükle\" izni isteyebilir; bu izin yalnızca yalıtılmış alandaki Dosyalar uygulaması içindir.")
                            Text("3. Android'in onay ekranında \"Yükle\"ye dokunun.")
                            if (liftedInstallBlock) Text("4. Kurulum bitince bu ekrana dönüp \"Kapat\"a dokunun; başka uygulama kurma engeli yeniden açılır.")
                            Text(SCOPE_NOTE, style = MaterialTheme.typography.bodySmall)
                            Button(onClick = { openDownloads() }, modifier = Modifier.fillMaxWidth()) { Text("İndirilenler'i aç") }
                        }
                        OutlinedButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Kapat") }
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
                { "\"$it\" yalıtılmış alanın İndirilenler klasörüne kaydedildi." },
                { "Dosya alınamadı: ${it.message}" },
            )
        }
    }

    private fun installNow() {
        val uri = apkUri ?: return
        // Alan genelindeki "başka uygulama kurma" engeli kurulum süresince kalkar; kurulum sonucu gelince
        // (InstallResultReceiver) veya bu ekran kapanınca geri konur.
        if (PermissionPolicy.isInstallBlocked(this)) liftedInstallBlock = PermissionPolicy.setInstallBlocked(this, false, remember = false)
        if (!ProfileInstaller.canInstall(this)) {
            status = "İlk kurulum için yalıtılmış alandaki APK Röntgen'e \"bilinmeyen uygulamaları yükle\" izni verin, " +
                "sonra bu ekrana dönüp yeniden dokunun."
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        installing = true
        status = "Kurulum hazırlanıyor…"
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ProfileInstaller.install(this@ReceiveApkActivity, uri, apkTitle) } }
            installing = false
            status = r.fold(
                { "Android'in onay ekranında \"Yükle\"ye dokunun. Kurulum bitince bu ekranı kapatabilirsiniz." },
                { "Kurulum başlatılamadı: ${it.message}" },
            )
        }
    }

    private fun openDownloads() {
        runCatching { startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { status = "İndirilenler açılamadı; bu alandaki Dosyalar uygulamasını elle açın." }
    }

    companion object {
        private const val SCOPE_NOTE =
            "Kurulan uygulama yalnızca bu alanda çalışır: kişisel fotoğraflarınızı, rehberinizi ve diğer uygulamalarınızı göremez. " +
                "Aynı telefonu ve internet bağlantısını kullanır; bu alanın içinde izin isteyebilir, gereksiz izinleri vermeyin."

        /** Profilin İndirilenler/APK Röntgen klasörüne kaydeder; kaydedilen dosya adını döndürür. */
        fun saveToDownloads(ctx: Context, from: Uri, title: String): String {
            val name = title.replace(Regex("[\\\\/:*?\"<>|]"), "_").let { if (it.endsWith(".apk", true)) it else "$it.apk" }
            val input = ctx.contentResolver.openInputStream(from) ?: error("dosya açılamadı")
            input.use { inp ->
                if (Build.VERSION.SDK_INT >= 29) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, name)
                        put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/APK Röntgen")
                    }
                    val target = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("kayıt oluşturulamadı")
                    ctx.contentResolver.openOutputStream(target).use { out -> inp.copyTo(requireNotNull(out)) }
                } else {
                    // Android 8–9: izin gerektirmeyen uygulamaya özel klasör.
                    val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: error("depolama yok")
                    File(dir, name).outputStream().use { out -> inp.copyTo(out) }
                }
            }
            return name
        }
    }
}
