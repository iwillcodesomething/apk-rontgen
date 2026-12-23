plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val appVersionName = providers.gradleProperty("apkRontgen.versionName").get()

/** 0.N.k -> ana*10000 + N*100 + k (bkz. docs/yol-haritasi/README.md). */
fun versionCodeOf(name: String): Int {
    val (major, minor, patch) = name.split(".").map { it.toInt() }
    require(minor in 0..99 && patch in 0..99) { "Sürüm adı 0.N.k biçiminde olmalı: $name" }
    return major * 10000 + minor * 100 + patch
}

// Test imzası: APK_RONTGEN_KEYSTORE ortam değişkeni (CI sırrı) varsa o; yoksa repodaki
// herkese açık signing/test-imza.p12 (yalnızca test; bkz. signing/README.md, docs/KARARLAR.md).
// Kalıcı yayın (Play) anahtarı bu dosyada ve repoda YOK (bkz. docs/ANAHTARLAR.md).
val envKeystore: String? = System.getenv("APK_RONTGEN_KEYSTORE")?.takeIf { it.isNotBlank() }
val testKeystore = envKeystore?.let { file(it) } ?: rootProject.file("signing/test-imza.p12")
fun envOr(name: String, fallback: String) =
    if (envKeystore != null) System.getenv(name)?.takeIf { it.isNotBlank() } ?: fallback else fallback

// V11: Play yükleme anahtarı. Yalnızca CI'da, APK_RONTGEN_UPLOAD_KEYSTORE (GitHub sırrından geçici dosya) ve
// APK_RONTGEN_PLAY_BUNDLE=1 birlikte verildiğinde Play AAB'si bununla imzalanır. Anahtar repoya hiç girmez.
val uploadKeystore: String? = System.getenv("APK_RONTGEN_UPLOAD_KEYSTORE")?.takeIf { it.isNotBlank() }
val playBundle = System.getenv("APK_RONTGEN_PLAY_BUNDLE") == "1" && uploadKeystore != null

// V18: kural paketlerini doğrulayan açık anahtar. CI'da sırdaki özel anahtardan türetilir (APK_RONTGEN_RULEPACK_PUB);
// yoksa repodaki test anahtarı (herkese açık, yalnızca test). Özel anahtar uygulamaya hiç girmez.
val rulePackPub: String = System.getenv("APK_RONTGEN_RULEPACK_PUB")?.takeIf { it.isNotBlank() }
    ?: rootProject.file("signing/kural-paketi-test.pub").readText().trim()
val rulePackTestKey = System.getenv("APK_RONTGEN_RULEPACK_PUB").isNullOrBlank()

android {
    testOptions { unitTests { isIncludeAndroidResources = true } }
    namespace = "com.apkrontgen.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.apkrontgen.app"
        minSdk = 26
        targetSdk = 36
        versionCode = versionCodeOf(appVersionName)
        versionName = appVersionName
        buildConfigField("String", "RULEPACK_PUB", "\"$rulePackPub\"")
        buildConfigField("boolean", "RULEPACK_TEST_KEY", "$rulePackTestKey")
    }

    signingConfigs {
        create("test") {
            storeFile = testKeystore
            storeType = "PKCS12"
            storePassword = envOr("APK_RONTGEN_KEYSTORE_PASSWORD", "apkrontgen-test")
            keyAlias = envOr("APK_RONTGEN_KEY_ALIAS", "apkrontgen-test")
            keyPassword = envOr("APK_RONTGEN_KEYSTORE_PASSWORD", "apkrontgen-test")
        }
        if (uploadKeystore != null) create("upload") {
            storeFile = file(uploadKeystore)
            storeType = "PKCS12"
            storePassword = System.getenv("APK_RONTGEN_UPLOAD_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("APK_RONTGEN_UPLOAD_KEY_ALIAS")
            keyPassword = System.getenv("APK_RONTGEN_UPLOAD_KEYSTORE_PASSWORD")
        }
    }

    // Dağıtım çeşitleri (Ekrem'in kararı, 2026-12-20; bkz. docs/KARARLAR.md):
    //  - github: tam izolasyon, yalıtılmış alana tek dokunuşla kurma (REQUEST_INSTALL_PACKAGES).
    //  - play:   aynı analiz + yalıtılmış alan, kurulum adım adım yönlendirmeyle (kısıtlı izin yok).
    flavorDimensions += "dagitim"
    productFlavors {
        create("github") {
            dimension = "dagitim"
            buildConfigField("boolean", "FULL_ISOLATION", "true")
        }
        create("play") {
            dimension = "dagitim"
            buildConfigField("boolean", "FULL_ISOLATION", "false")
        }
    }

    buildTypes {
        release {
            // V11: R8 küçültme açık. Kendi kodumuz ve yansıma kullanabilen kütüphaneler korunur
            // (app/proguard-rules.pro); yalnızca kullanılmayan AndroidX/Compose/Kotlin kodu atılır.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (playBundle) "upload" else "test")
        }
    }

    sourceSets {
        // Kural JSON'ları tek kaynaktan: rules/data -> assets/rules/*.json
        named("main") { assets.srcDir("../rules/data") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        // V13: Shizuku kullanıcı hizmeti (yalnızca GitHub sürümü, src/github/aidl).
        aidl = true
    }

    packaging {
        resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }

    lint {
        abortOnError = false
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

base.archivesName.set("apk-rontgen-$appVersionName")

dependencies {
    implementation(project(":rules"))
    // Temizlenmiş kopya (V7 Katman 2) yalnızca GitHub sürümünde: Play sürümü bu kodu hiç içermez.
    "githubImplementation"(project(":cleaner"))
    // V13: ikinci profil olmadan ana telefonda koruma (Shizuku, MIT). Yalnızca GitHub sürümü.
    "githubImplementation"(libs.shizuku.api)
    "githubImplementation"(libs.shizuku.provider)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    // V28: uygulama katmanı testleri (Robolectric, MIT; yalnızca testler, APK'ye girmez).
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    // Test etkinliği yalnızca hata ayıklama derlemesine girer; yayın APK'sinde yok.
    debugImplementation(libs.compose.ui.test.manifest)
}

tasks.withType<Test>().configureEach {
    systemProperty("fixtures.dir", rootProject.file("fixtures").absolutePath)
    // Robolectric Android çerçevesini ilk çalıştırmada indirir; Maven Central bu büyük dosyalarda IP başına sınır
    // uyguladığı için Google aynasından alınır.
    systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
    maxHeapSize = "2g"
    // Kural paketi içe aktarma testi, uygulamaya gömülü açık anahtarın eşi olan özel anahtarla imzalar
    // (CI'da sırdan türetilen geçici dosya, yerelde repodaki test anahtarı).
    systemProperty("rulepack.pem", System.getenv("RP_PEM")?.takeIf { it.isNotBlank() }?.let { rootProject.file(it).absolutePath }
        ?: rootProject.file("signing/kural-paketi-test.pem").absolutePath)
}
