plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    api(libs.kotlinx.serialization.json)
    implementation(libs.apksig)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
}

// Fikstür çıkarıcı: gerçek bir APK'den zararsız fikstür (ApkFacts JSON + okunabilir manifest) üretir.
// Kullanım: ./gradlew :core-analysis:extractFixture --args="<apk> <çıktı-klasörü> [ad]"
tasks.register<JavaExec>("extractFixture") {
    group = "apk-rontgen"
    description = "APK'den fikstür çıkarır (ikili dosya repoya girmez)."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.apkrontgen.core.tools.ExtractFixtureKt")
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
}

tasks.withType<Test>().configureEach {
    systemProperty("fixtures.dir", rootProject.file("fixtures").absolutePath)
}
