package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Oyun). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

fun ozel(a: Activity) {
    com.google.android.gms.ads.MobileAds.initialize(a)
    com.appsflyer.AppsFlyerLib.getInstance().init("ornek", null, a)
    com.facebook.appevents.AppEventsLogger.newLogger(a).logEvent("seviye")
    com.google.firebase.analytics.FirebaseAnalytics.getInstance(a).logEvent("x", null)
}
