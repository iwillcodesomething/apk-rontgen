package com.apkrontgen.app.flavor

import android.net.Uri
import androidx.compose.runtime.Composable
import com.apkrontgen.app.safecopy.SafeCopyScreen as GithubSafeCopyScreen
import com.apkrontgen.rules.Report

/** GitHub sürümü: temizlenmiş kopya (Katman 2) vardır. */
object Flavor {
    const val SAFE_COPY_AVAILABLE = true

    @Composable
    fun SafeCopyScreen(report: Report, source: Uri, onBack: () -> Unit) = GithubSafeCopyScreen(report, source, onBack)
}
