package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek VPN). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

class Tunel : android.net.VpnService() {
    override fun onStartCommand(i: android.content.Intent?, f: Int, s: Int): Int {
        Builder().addAddress("10.8.0.2", 32).addRoute("0.0.0.0", 0).addDnsServer("1.1.1.1").establish(); return START_STICKY
    }
}
fun ozel(a: Activity) { android.net.VpnService.prepare(a); okhttp3.OkHttpClient().newCall(okhttp3.Request.Builder().url("https://api.ornekvpn.org/sunucular").build()) }
