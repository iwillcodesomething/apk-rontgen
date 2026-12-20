plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

// Kural JSON'ları tek kaynaktan gelir: rules/data/rules/*.json.
// JVM testleri bunları sınıf yolundan okur; uygulama aynı klasörü assets/rules olarak paketler.
sourceSets {
    named("main") { resources.srcDir("data") }
}

dependencies {
    api(project(":core-analysis"))
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
}
