package com.apkrontgen.app.flavor

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import com.apkrontgen.rules.Report

/**
 * Play sürümü: temizlenmiş kopya yok (Google Play, uygulamaların başka uygulamaları değiştirip
 * yeniden imzalamasına izin vermiyor). Ana telefonda koruma (Shizuku) da yok; izin engelleme (Katman 1) her iki sürümde de vardır.
 */
object Flavor {
    const val SAFE_COPY_AVAILABLE = false
    const val GUARD_AVAILABLE = false

    @Composable
    fun SafeCopyScreen(report: Report, source: Uri, onBack: () -> Unit) = Unit

    @Composable
    fun GuardScreen(initialPackage: String?, onBack: () -> Unit) = Unit

    fun installAndGuard(ctx: Context, apk: Uri, pkg: String, title: String): Intent? = null

    fun afterInstall(ctx: Context) = Unit

    fun onAppStart(ctx: Context) = Unit

    const val GUARD_ACTION = "com.apkrontgen.app.KORUMA_AC"
}
