package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Banka). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

fun ozel(a: Activity) {
    a.window.setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE, android.view.WindowManager.LayoutParams.FLAG_SECURE)
    if (com.scottyab.rootbeer.RootBeer(a).isRooted) Log.w("b", "root")
    com.google.android.gms.auth.api.phone.SmsRetriever.getClient(a).startSmsRetriever()
    com.google.android.play.core.integrity.IntegrityManagerFactory.create(a)
    androidx.biometric.BiometricManager.from(a).canAuthenticate(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG)
    okhttp3.OkHttpClient().newCall(okhttp3.Request.Builder().url("https://api.ornekbanka.com.tr/v1/hesaplar").build())
}
