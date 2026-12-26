package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Telefon). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

class Arama : android.telecom.InCallService() {
    override fun onCallAdded(call: android.telecom.Call) { call.answer(0) }
}
fun ozel(a: Activity) {
    a.getSystemService(android.telecom.TelecomManager::class.java).placeCall(android.net.Uri.parse("tel:5550000000"), null)
    a.contentResolver.query(android.provider.CallLog.Calls.CONTENT_URI, null, null, null, null)?.close()
    val wm = a.getSystemService(android.view.WindowManager::class.java)
    wm.addView(android.widget.TextView(a), android.view.WindowManager.LayoutParams(android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, 0, android.graphics.PixelFormat.TRANSLUCENT))
}
