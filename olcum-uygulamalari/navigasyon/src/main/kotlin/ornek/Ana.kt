package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Harita). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

class Rota : android.app.Service() {
    override fun onBind(i: android.content.Intent?) = null
    override fun onCreate() {
        super.onCreate()
        val c = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(this)
        try { c.lastLocation.addOnSuccessListener { Log.d("k", it.toString()) } } catch (e: SecurityException) {}
        okhttp3.OkHttpClient().newCall(okhttp3.Request.Builder().url("https://tiles.ornek.org/1/1/1.png").build())
    }
}
fun ozel(a: Activity) { a.startService(android.content.Intent(a, Rota::class.java)) }
