package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Adımsayar). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

fun ozel(a: Activity) {
    val sm = a.getSystemService(android.hardware.SensorManager::class.java); sm.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_COUNTER)
    a.getSystemService(android.bluetooth.BluetoothManager::class.java).adapter?.bluetoothLeScanner
}
