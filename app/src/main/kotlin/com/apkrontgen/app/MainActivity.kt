package com.apkrontgen.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.apkrontgen.app.analysis.AnalysisViewModel
import com.apkrontgen.app.ui.AppRoot
import com.apkrontgen.app.ui.theme.ApkRontgenTheme

class MainActivity : ComponentActivity() {
    private val analysis: AnalysisViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            ApkRontgenTheme { AppRoot(vm = analysis) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Paylaş menüsü ("APK Röntgen ile incele") ve "Birlikte aç" ile gelen APK. */
    private fun handleIntent(intent: Intent?) {
        // V17: otomatik tarama bildirimi: tek uygulamaysa raporu, birden fazlaysa geçmişi aç.
        if (intent?.action == com.apkrontgen.app.otomatik.AutoScan.ACTION_OPEN_REPORT) {
            val pkg = intent.getStringExtra(com.apkrontgen.app.otomatik.AutoScan.EXTRA_PACKAGE)
            if (pkg != null) analysis.analyzeInstalled(pkg) else analysis.requestHistory()
            return
        }
        if (intent?.action == com.apkrontgen.app.flavor.Flavor.GUARD_ACTION) { analysis.requestGuard(); return }
        val uri: Uri? = when (intent?.action) {
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
            Intent.ACTION_VIEW -> intent.data
            else -> null
        }
        if (uri != null) analysis.analyze(uri)
    }
}
