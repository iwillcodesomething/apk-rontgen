package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Mesajlaşma). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

class Push : com.google.firebase.messaging.FirebaseMessagingService() {
    override fun onMessageReceived(m: com.google.firebase.messaging.RemoteMessage) { Log.d("p", m.data.toString()) }
}
class Acilis : android.content.BroadcastReceiver() {
    override fun onReceive(c: Context, i: android.content.Intent) {
        androidx.work.WorkManager.getInstance(c).enqueue(androidx.work.OneTimeWorkRequest.from(Esitle::class.java))
    }
}
class Esitle(c: Context, p: androidx.work.WorkerParameters) : androidx.work.Worker(c, p) {
    override fun doWork(): Result {
        val ws = okhttp3.OkHttpClient().newWebSocket(okhttp3.Request.Builder().url("wss://chat.ornek.org/ws").build(), object : okhttp3.WebSocketListener() {})
        ws.send("ping"); return Result.success()
    }
}
fun ozel(a: Activity) {
    val cur = a.contentResolver.query(android.provider.ContactsContract.Contacts.CONTENT_URI, null, null, null, null); cur?.close()
    androidx.camera.lifecycle.ProcessCameraProvider.getInstance(a)
    android.media.MediaRecorder(a).release()
}
