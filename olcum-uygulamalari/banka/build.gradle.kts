plugins { id("com.android.application") }
android {
    namespace = "org.ornek.banka"
    compileSdk = 36
    defaultConfig { applicationId = "org.ornek.banka"; minSdk = 26; targetSdk = 36; versionCode = 1; versionName = "1.0" }
    signingConfigs { create("olcum") { storeFile = file(System.getenv("OLCUM_KEYSTORE") ?: "olcum.jks"); storePassword = "olcum1"; keyAlias = "olcum"; keyPassword = "olcum1" } }
    buildTypes { release { isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "kurallar.pro"); signingConfig = signingConfigs.getByName("olcum") } }
}
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("com.google.android.gms:play-services-auth-api-phone:18.1.0")
    implementation("com.google.android.play:integrity:1.4.0")
    implementation("com.scottyab:rootbeer-lib:0.1.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
}
