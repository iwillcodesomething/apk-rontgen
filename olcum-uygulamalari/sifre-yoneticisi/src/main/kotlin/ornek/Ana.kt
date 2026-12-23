package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Şifre Kasası). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

class Erisim : android.accessibilityservice.AccessibilityService() {
    override fun onAccessibilityEvent(e: android.view.accessibility.AccessibilityEvent?) { val n = rootInActiveWindow; n?.findAccessibilityNodeInfosByViewId("password") }
    override fun onInterrupt() {}
}
class Otodoldur : android.service.autofill.AutofillService() {
    override fun onFillRequest(r: android.service.autofill.FillRequest, s: android.os.CancellationSignal, c: android.service.autofill.FillCallback) { c.onSuccess(null) }
    override fun onSaveRequest(r: android.service.autofill.SaveRequest, c: android.service.autofill.SaveCallback) { c.onSuccess() }
}
fun ozel(a: Activity) {
    val wm = a.getSystemService(android.view.WindowManager::class.java)
    val v = android.widget.TextView(a)
    wm.addView(v, android.view.WindowManager.LayoutParams(android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, 0, android.graphics.PixelFormat.TRANSLUCENT))
    okhttp3.OkHttpClient().newCall(okhttp3.Request.Builder().url("https://kasa.ornek.org/api/sync").build())
}
