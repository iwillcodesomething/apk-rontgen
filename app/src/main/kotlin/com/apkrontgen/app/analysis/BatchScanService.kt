package com.apkrontgen.app.analysis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.apkrontgen.app.MainActivity
import com.apkrontgen.app.R
import com.apkrontgen.core.i18n.t
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * V12: toplu tarama sürerken ön plan hizmeti. Tarama [BatchViewModel] içinde (süreç boyunca tek örnek) yürür;
 * bu hizmet yalnızca Android'in uygulamayı arka planda kapatmasını önler ve ilerleme bildirimini gösterir.
 * Ağ erişimi yoktur ve gerekmez (APK Röntgen'in INTERNET izni yok).
 */
class BatchScanService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val scanner = BatchViewModel.get(this)
        if (intent?.action == ACTION_STOP) {
            scanner.stop()
            stop()
            return START_NOT_STICKY
        }
        val first = notification(0, scanner.state.value.items.size)
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(ID, first)
        if (!started) {
            started = true
            scope.launch {
                scanner.state.collectLatest { s ->
                    val done = s.items.count { it.status is ItemStatus.Done || it.status is ItemStatus.Failed }
                    if (!s.running) {
                        finished(done, s.items.size, s.items.count { (it.status as? ItemStatus.Done)?.let { d -> d.levelOrdinal >= 2 } == true })
                        stop()
                    } else getSystemService(NotificationManager::class.java).notify(ID, notification(done, s.items.size))
                }
            }
        }
        // Süreç sistem tarafından kapatılırsa hizmet yeniden başlatılmaz; liste yeniden açılınca tarama kaldığı yerden sürer.
        return START_NOT_STICKY
    }

    private fun stop() {
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_DETACH) else @Suppress("DEPRECATION") stopForeground(false)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun notification(done: Int, total: Int): Notification {
        channel(this)
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, BatchScanService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(t("Uygulamalar taranıyor", "Scanning apps"))
            .setContentText(t("$done / $total tarandı", "$done / $total scanned"))
            .setProgress(total.coerceAtLeast(1), done, total == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .addAction(0, t("Durdur", "Stop"), stopIntent)
            .build()
    }

    private fun finished(done: Int, total: Int, suspicious: Int) {
        val text = if (suspicious > 0) t("$done / $total tarandı · $suspicious uygulama şüpheli veya zararlı görünüyor", "$done / $total scanned · $suspicious app(s) look suspicious or malicious")
        else t("$done / $total tarandı · şüpheli uygulama bulunmadı", "$done / $total scanned · no suspicious apps found")
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(t("Tarama bitti", "Scan finished"))
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
        getSystemService(NotificationManager::class.java).notify(ID, n)
    }

    companion object {
        private const val CHANNEL = "tarama"
        private const val ID = 4101
        private const val ACTION_STOP = "com.apkrontgen.app.TARAMAYI_DURDUR"

        fun start(ctx: Context) {
            runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, BatchScanService::class.java)) }
        }

        private fun channel(ctx: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) nm.createNotificationChannel(
                NotificationChannel(CHANNEL, t("Tarama ilerlemesi", "Scan progress"), NotificationManager.IMPORTANCE_LOW),
            )
        }
    }
}
