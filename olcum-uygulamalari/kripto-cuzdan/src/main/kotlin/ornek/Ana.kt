package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Cüzdan). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

fun ozel(a: Activity) {
    val cm = a.getSystemService(android.content.ClipboardManager::class.java)
    cm.setPrimaryClip(android.content.ClipData.newPlainText("adres", "kullanicinin-adresi"))
    cm.addPrimaryClipChangedListener { Log.d("p", "pano") }
    Log.d("c", "Write down your recovery phrase and keep it offline")
    com.google.mlkit.vision.barcode.BarcodeScanning.getClient()
    okhttp3.OkHttpClient().newCall(okhttp3.Request.Builder().url("https://api.ornekcuzdan.org/v1/fiyat").build())
}
