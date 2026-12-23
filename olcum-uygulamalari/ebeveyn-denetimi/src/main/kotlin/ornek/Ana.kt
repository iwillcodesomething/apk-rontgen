package ornek

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log

/** Yanlış alarm ölçümü için meşru örnek uygulama (Örnek Aile Koruma). Gerçek SDK'lar, sahte uç noktalar. */
class Ana : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); runCatching { ozel(this) } }
}

class Yonetici : android.app.admin.DeviceAdminReceiver()
class Engel : android.accessibilityservice.AccessibilityService() {
    override fun onAccessibilityEvent(e: android.view.accessibility.AccessibilityEvent?) { if (e?.packageName == "com.oyun") performGlobalAction(GLOBAL_ACTION_HOME) }
    override fun onInterrupt() {}
}
fun ozel(a: Activity) {
    val u = a.getSystemService(android.app.usage.UsageStatsManager::class.java); u.queryUsageStats(0, 0, System.currentTimeMillis())
    a.getSystemService(android.app.admin.DevicePolicyManager::class.java).lockNow()
    com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(a)
    a.packageManager.getInstalledPackages(0)
}
