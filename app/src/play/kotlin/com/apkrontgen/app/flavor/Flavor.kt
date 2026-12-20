package com.apkrontgen.app.flavor

import android.net.Uri
import androidx.compose.runtime.Composable
import com.apkrontgen.rules.Report

/**
 * Play sürümü: temizlenmiş kopya yok (Google Play, uygulamaların başka uygulamaları değiştirip
 * yeniden imzalamasına izin vermiyor). İzin engelleme (Katman 1) her iki sürümde de vardır.
 */
object Flavor {
    const val SAFE_COPY_AVAILABLE = false

    @Composable
    fun SafeCopyScreen(report: Report, source: Uri, onBack: () -> Unit) = Unit
}
