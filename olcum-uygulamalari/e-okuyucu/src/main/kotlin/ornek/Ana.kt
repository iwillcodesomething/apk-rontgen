package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Kitap Okuyucu). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

class Acilis : android.content.BroadcastReceiver() { override fun onReceive(c: android.content.Context, i: android.content.Intent) { Log.d("a", "hatirlatici") } }
fun ozel(a: Activity) {
    // Ses tuşuyla sayfa çevirme: sayfa görünümüne kaydırma hareketi gönderilir.
    val v = android.view.View(a)
    val t = android.os.SystemClock.uptimeMillis()
    val down = android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, 900f, 500f, 0)
    val up = android.view.MotionEvent.obtain(t, t + 50, android.view.MotionEvent.ACTION_UP, 100f, 500f, 0)
    v.dispatchTouchEvent(down); v.dispatchTouchEvent(up); down.recycle(); up.recycle()
    com.google.android.gms.ads.MobileAds.initialize(a)
    com.google.android.gms.ads.AdView(a)
}
