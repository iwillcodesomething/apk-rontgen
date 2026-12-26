package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Mesajlar (SMS)). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

class SmsAl : android.content.BroadcastReceiver() { override fun onReceive(c: Context, i: android.content.Intent) { android.provider.Telephony.Sms.Intents.getMessagesFromIntent(i) } }
class Acilis : android.content.BroadcastReceiver() { override fun onReceive(c: Context, i: android.content.Intent) {} }
fun ozel(a: Activity) {
    a.getSystemService(android.telephony.SmsManager::class.java).sendTextMessage("5550000000", null, "merhaba", null, null)
    a.contentResolver.query(android.provider.Telephony.Sms.CONTENT_URI, null, null, null, null)?.close()
}
