plugins {
    jacoco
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

// V23: bozuk girdi denetimi (fuzz). Telefona yakın bellekle çalışır.
// Kullanım: ./gradlew :core-analysis:fuzz --args="core-analysis/src/test/resources/apks 20000 1"
tasks.register<JavaExec>("fuzz") {
    group = "apk-rontgen"
    description = "Ayrıştırıcıları bozuk girdilerle dener (çökme, bellek, zaman sınırı)."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.apkrontgen.core.tools.FuzzCliKt")
    workingDir = rootProject.projectDir
    jvmArgs("-Xmx256m", "-Xss1m", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
}

// V24: büyük APK hız/bellek ölçümü. Kullanım: ./gradlew :core-analysis:perf --args="<apk> ..." [-PperfHeap=128m]
tasks.register<JavaExec>("perf") {
    group = "apk-rontgen"
    description = "APK tarama süresi ve tepe bellek."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.apkrontgen.core.tools.PerfCliKt")
    workingDir = rootProject.projectDir
    jvmArgs("-Xmx" + (project.findProperty("perfHeap") ?: "256m"), "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
}

// V26: test kapsamı (JaCoCo, EPL-2.0, yalnızca derleme aracı; APK'ye girmez).
jacoco { toolVersion = "0.8.14" }
tasks.named<JacocoReport>("jacocoTestReport") {
    dependsOn(tasks.named("test"))
    reports { xml.required.set(true); html.required.set(true); csv.required.set(true) }
    classDirectories.setFrom(files(classDirectories.files.map { fileTree(it) { exclude("**/tools/**") } }))
}
// Kapsam alt sınırı: ölçülen değerin biraz altında; düşerse CI kırmızı olur (yeni kod testsiz kalmasın).
tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    dependsOn(tasks.named("jacocoTestReport"))
    classDirectories.setFrom(files(classDirectories.files.map { fileTree(it) { exclude("**/tools/**") } }))
    violationRules {
        rule {
            limit { counter = "LINE"; minimum = "0.94".toBigDecimal() }
            limit { counter = "BRANCH"; minimum = "0.74".toBigDecimal() }
        }
    }
}
