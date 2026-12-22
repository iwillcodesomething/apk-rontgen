package com.apkrontgen.app.guard

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.apkrontgen.app.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

/**
 * V13: Shizuku bağlantısı. Shizuku, telefonun "Kablosuz hata ayıklama" özelliğiyle root olmadan kabuk (adb shell)
 * yetkisi verir. APK Röntgen bu yetkiyle başka bir uygulamanın izinlerini kapatır, arka planda çalışmasını engeller,
 * internetini keser ve askıya alır. Shizuku ağ bağlantısı gerektirmez; APK Röntgen'in INTERNET izni yoktur.
 */
object Kabuk {
    enum class Durum { YUKLU_DEGIL, CALISMIYOR, IZIN_YOK, HAZIR }

    const val SHIZUKU_PAKETI = "moe.shizuku.privileged.api"
    private const val IZIN_KODU = 4207

    fun durum(ctx: Context): Durum {
        val installed = runCatching { ctx.packageManager.getPackageInfo(SHIZUKU_PAKETI, 0); true }.getOrDefault(false)
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        return when {
            !running && !installed -> Durum.YUKLU_DEGIL
            !running -> Durum.CALISMIYOR
            runCatching { Shizuku.isPreV11() }.getOrDefault(true) -> Durum.CALISMIYOR
            runCatching { Shizuku.checkSelfPermission() }.getOrDefault(PackageManager.PERMISSION_DENIED) != PackageManager.PERMISSION_GRANTED -> Durum.IZIN_YOK
            else -> Durum.HAZIR
        }
    }

    /** Shizuku'nun kendi izin penceresini açar; sonuç [onResult]'a gelir. */
    fun izinIste(onResult: (Boolean) -> Unit) {
        val l = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != IZIN_KODU) return
                Shizuku.removeRequestPermissionResultListener(this)
                onResult(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
        runCatching {
            Shizuku.addRequestPermissionResultListener(l)
            Shizuku.requestPermission(IZIN_KODU)
        }.onFailure { onResult(false) }
    }

    @Volatile private var servis: IKabukServisi? = null

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(BuildConfig.APPLICATION_ID, KabukServisi::class.java.name))
            .daemon(false)
            .processNameSuffix("kabuk")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private suspend fun bagla(): IKabukServisi? {
        servis?.takeIf { it.asBinder().pingBinder() }?.let { return it }
        val d = CompletableDeferred<IKabukServisi?>()
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                val s = binder?.takeIf { it.pingBinder() }?.let { IKabukServisi.Stub.asInterface(it) }
                servis = s
                d.complete(s)
            }
            override fun onServiceDisconnected(name: ComponentName?) { servis = null }
        }
        withContext(Dispatchers.Main) { runCatching { Shizuku.bindUserService(args, conn) }.onFailure { d.complete(null) } }
        return withTimeoutOrNull(10_000) { d.await() }
    }

    data class Sonuc(val kod: Int, val cikti: String) { val basarili get() = kod == 0 }

    /** Komutu kabuk yetkisiyle çalıştırır. Shizuku hazır değilse kod -1 döner. */
    suspend fun calistir(vararg komut: String): Sonuc = withContext(Dispatchers.IO) {
        val s = bagla() ?: return@withContext Sonuc(-1, "Shizuku bağlı değil")
        val raw = runCatching { s.run(arrayOf(*komut)) }.getOrElse { servis = null; return@withContext Sonuc(-1, it.message.orEmpty()) }
        Sonuc(raw.substringBefore('\n').toIntOrNull() ?: 1, raw.substringAfter('\n', ""))
    }
}
