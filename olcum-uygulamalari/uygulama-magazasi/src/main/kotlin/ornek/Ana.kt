package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Uygulama Deposu). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

fun ozel(a: Activity) {
    val body = okhttp3.OkHttpClient().newCall(okhttp3.Request.Builder().url("https://depo.ornek.org/repo/uygulama.apk").build()).execute().body!!
    val pi = a.packageManager.packageInstaller
    val s = pi.openSession(pi.createSession(android.content.pm.PackageInstaller.SessionParams(android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL)))
    s.openWrite("a.apk", 0, -1).use { body.byteStream().copyTo(it) }
    s.commit(android.app.PendingIntent.getBroadcast(a, 0, android.content.Intent("x"), android.app.PendingIntent.FLAG_IMMUTABLE).intentSender)
}
