# APK Röntgen R8 kuralları (V11). İlke: kendi kodumuz ve yansıma kullanabilen kütüphaneler korunur;
# küçültme yalnızca kullanılmayan AndroidX/Compose/Kotlin kodunu atar. Yığın izleri okunur kalsın diye
# karartma (obfuscation) kapalı: hata raporları cihazdan çıkmadığı için okunur iz Ekrem'in işine yarar.
-dontobfuscate

# Kendi modüllerimiz: çekirdek analiz, kurallar, temizleyici, uygulama.
-keep class com.apkrontgen.** { *; }

# apksig: imza şemaları ve güvenlik sağlayıcıları.
-keep class com.android.apksig.** { *; }
-dontwarn com.android.apksig.**

# dexlib2 / smali ve bağımlılıkları (yalnızca GitHub sürümü).
-keep class com.android.tools.smali.** { *; }
-dontwarn com.android.tools.smali.**
-dontwarn com.google.common.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn com.google.j2objc.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**

# kotlinx.serialization: kütüphane kendi kurallarını getirir; @Serializable sınıflarımız yukarıda korunuyor.

# V13: Shizuku API (kullanıcı hizmeti Shizuku tarafından yansımayla oluşturulur; KabukServisi yukarıda korunuyor).
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-dontwarn rikka.shizuku.**

# V23/V24: geliştirici araçları (fuzz, perf) uygulamada çalışmaz; JVM yönetim API'leri Android'de yok.
-dontwarn java.lang.management.**
