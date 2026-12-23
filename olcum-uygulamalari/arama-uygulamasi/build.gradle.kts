plugins { id("com.android.application") }
android {
    namespace = "org.ornek.telefon"
    compileSdk = 36
    defaultConfig { applicationId = "org.ornek.telefon"; minSdk = 26; targetSdk = 36; versionCode = 1; versionName = "1.0" }
    signingConfigs { create("olcum") { storeFile = file(System.getenv("OLCUM_KEYSTORE") ?: "olcum.jks"); storePassword = "olcum1"; keyAlias = "olcum"; keyPassword = "olcum1" } }
    buildTypes { release { isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "kurallar.pro"); signingConfig = signingConfigs.getByName("olcum") } }
}
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")

}
