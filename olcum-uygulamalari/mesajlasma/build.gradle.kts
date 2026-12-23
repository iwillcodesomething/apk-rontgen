plugins { id("com.android.application") }
android {
    namespace = "org.ornek.mesaj"
    compileSdk = 36
    defaultConfig { applicationId = "org.ornek.mesaj"; minSdk = 26; targetSdk = 36; versionCode = 1; versionName = "1.0" }
    signingConfigs { create("olcum") { storeFile = file(System.getenv("OLCUM_KEYSTORE") ?: "olcum.jks"); storePassword = "olcum1"; keyAlias = "olcum"; keyPassword = "olcum1" } }
    buildTypes { release { isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "kurallar.pro"); signingConfig = signingConfigs.getByName("olcum") } }
}
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
}
