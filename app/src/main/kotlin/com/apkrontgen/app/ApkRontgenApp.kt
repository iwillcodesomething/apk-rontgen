package com.apkrontgen.app

import android.app.Application
import android.content.res.Configuration
import com.apkrontgen.core.i18n.Tr
import java.util.Locale

/**
 * V9: dil seçimi uygulama süreci başlarken yapılır (ekranlar, yalıtılmış alandaki kurulum ekranı,
 * kurulum sonucu alıcısı ve VPN servisi aynı dili kullanır). Sistem dili Türkçe ise Türkçe, değilse İngilizce.
 */
class ApkRontgenApp : Application() {
    override fun onCreate() {
        super.onCreate()
        applyLanguage(resources.configuration)
        // V17: kurulum/güncellemede otomatik tarama (ayardan kapatılabilir).
        runCatching { com.apkrontgen.app.otomatik.AutoScan.schedule(this) }
        runCatching { com.apkrontgen.app.otomatik.AutoScan.listenWhileRunning(this) }
        runCatching { com.apkrontgen.app.flavor.Flavor.onAppStart(this) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyLanguage(newConfig)
    }

    private fun applyLanguage(c: Configuration) {
        val locale: Locale? = if (c.locales.isEmpty) null else c.locales[0]
        Tr.lang = Tr.fromLocale(locale?.language)
    }
}
