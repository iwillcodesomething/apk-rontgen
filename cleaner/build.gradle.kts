plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

// Temizlenmiş kopya (V7): yalnızca GitHub sürümüne girer (app: githubImplementation).
// Yalnızca manifest/bileşen düzeyinde değişiklik yapar; DEX koduna dokunmaz.
dependencies {
    api(project(":rules"))
    implementation(libs.apksig)
    // DEX okuma/yazma: dexlib2 (BSD-3-Clause) + Guava (Apache-2.0). Yalnızca derin temizlik için.
    implementation(libs.dexlib2)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
}

tasks.withType<Test>().configureEach {
    systemProperty("fixtures.dir", rootProject.file("fixtures").absolutePath)
    systemProperty("repo.dir", rootProject.projectDir.absolutePath)
    systemProperty("test.apks.dir", rootProject.file("core-analysis/src/test/resources/apks").absolutePath)
}

tasks.register<JavaExec>("clean-apk") {
    group = "apk-rontgen"
    description = "APK'den temiz kopya üretir (yalnızca yerel deneme için)."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.apkrontgen.cleaner.tools.CleanCliKt")
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
}
