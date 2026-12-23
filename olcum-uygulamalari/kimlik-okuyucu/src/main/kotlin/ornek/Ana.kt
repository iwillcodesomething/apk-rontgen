package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Kimlik Doğrulama). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

fun ozel(a: Activity) {
    val nfc = android.nfc.NfcAdapter.getDefaultAdapter(a)
    nfc?.enableReaderMode(a, { tag -> val d = android.nfc.tech.IsoDep.get(tag); d.connect(); d.transceive(byteArrayOf(0, -92, 4, 12)) }, android.nfc.NfcAdapter.FLAG_READER_NFC_A, null)
    com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS)
    okhttp3.OkHttpClient().newCall(okhttp3.Request.Builder().url("https://dogrula.ornekbanka.com.tr/v1/kimlik").build())
}
