package com.apkrontgen.app.guard

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.apkrontgen.app.MainActivity
import com.apkrontgen.app.R
import com.apkrontgen.core.i18n.t
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

/**
 * V20: Android, internet engelini (cmd connectivity) telefon yeniden başlayınca siler ve Shizuku da kapanır.
 * Açılışta korunan uygulama varsa "Shizuku'yu başlatın" bildirimi gösterilir; Shizuku hazır olur olmaz (uygulama
 * açıkken) korumalar kendiliğinden yeniden uygulanır ve bildirim kalkar. İzinler, arka plan ve askıya alma kalıcıdır.
 */
object YenidenBaslatma {
    const val ACTION_KORUMA = "com.apkrontgen.app.KORUMA_AC"
    private const val CHANNEL = "koruma-bekliyor"
    private const val ID = 4301
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var dinleniyor = false

    /** Uygulama süreci başlarken: Shizuku bağlanınca korumaları yeniden uygula. */
    fun dinle(ctx: Context) {
        if (dinleniyor) return
        dinleniyor = true
        val app = ctx.applicationContext
        runCatching {
            Shizuku.addBinderReceivedListenerSticky {
                scope.launch {
                    if (Kabuk.durum(app) == Kabuk.Durum.HAZIR) {
                        Koruma.yenidenUygula(app)
                        NotificationManagerCompat.from(app).cancel(ID)
                    }
                }
            }
        }
    }

    fun acilista(ctx: Context) {
        val bekleyen = Koruma.internetiBekleyen(ctx)
        if (bekleyen.isEmpty()) return
        if (Kabuk.durum(ctx) == Kabuk.Durum.HAZIR) { scope.launch { Koruma.yenidenUygula(ctx.applicationContext) }; return }
        bildir(ctx, bekleyen.size)
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun bildir(ctx: Context, n: Int) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) nm.createNotificationChannel(
                NotificationChannel(CHANNEL, t("Korumalar bekliyor", "Protection waiting"), NotificationManager.IMPORTANCE_HIGH),
            )
        }
        val ac = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).setAction(ACTION_KORUMA)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val text = t("Telefon yeniden başladı; $n korunan uygulamanın internet engeli bekliyor. Shizuku'yu açıp \"Başlat\"a dokunun, sonra APK Röntgen'i açın.",
            "The phone restarted; the internet block for $n protected app(s) is waiting. Open Shizuku and tap \"Start\", then open APK Röntgen.")
        val b = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(t("Shizuku'yu başlatın, korumalar bekliyor", "Start Shizuku, protection is waiting"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(ac)
            .setAutoCancel(true)
        ctx.packageManager.getLaunchIntentForPackage(Kabuk.SHIZUKU_PAKETI)?.let { i ->
            b.addAction(0, t("Shizuku'yu aç", "Open Shizuku"), PendingIntent.getActivity(ctx, 1, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE))
        }
        val nm = NotificationManagerCompat.from(ctx)
        if (nm.areNotificationsEnabled()) nm.notify(ID, b.build())
    }
}

class AcilisAlicisi : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED) return
        runCatching { YenidenBaslatma.acilista(ctx) }
    }
}
