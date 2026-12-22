package com.apkrontgen.app.isolation

import android.content.Context
import android.content.Intent

/**
 * Play sürümü: "İnternetsiz çalıştır" yok. Google Play, VpnService'i yalnızca VPN'i ana işlevi olan
 * uygulamalara açıyor; APK Röntgen'in ana işlevi analiz olduğundan bu özellik yalnızca GitHub sürümünde.
 * Arayüz bu nesnenin AVAILABLE değerine bakarak seçeneği gizler.
 */
object NetBlock {
    const val AVAILABLE = false
    fun blockedPackages(ctx: Context): Set<String> = emptySet()
    fun isBlocked(ctx: Context, pkg: String) = false
    fun remember(ctx: Context, pkg: String, blocked: Boolean) = Unit
    fun set(ctx: Context, pkg: String, blocked: Boolean): Intent? = null
    fun refresh(ctx: Context): Intent? = null
}
