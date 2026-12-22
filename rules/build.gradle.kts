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

tasks.withType<Test>().configureEach {
    systemProperty("fixtures.dir", rootProject.file("fixtures").absolutePath)
}

tasks.register<JavaExec>("report") {
    group = "apk-rontgen"
    description = "APK veya fikstür JSON'u için konsol raporu."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.apkrontgen.rules.tools.ReportCliKt")
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
}

tasks.register<JavaExec>("measure") {
    group = "apk-rontgen"
    description = "V10: fikstür ve cihaz dışa aktarımları üzerinde puan dağılımı / yanlış pozitif ölçümü."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.apkrontgen.rules.tools.MeasureCliKt")
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
    workingDir = rootProject.projectDir
}

tasks.register<JavaExec>("fixture") {
    group = "apk-rontgen"
    description = "V11: APK klasöründen <sha256>.facts.json fikstürleri üretir (ikili dosya kopyalanmaz)."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.apkrontgen.rules.tools.FixtureCliKt")
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
    workingDir = rootProject.projectDir
}

tasks.register<JavaExec>("pack") {
    group = "apk-rontgen"
    description = "V18: imzalı çevrimdışı kural paketi (.arpack) üretir."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.apkrontgen.rules.tools.PackCliKt")
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
    workingDir = rootProject.projectDir
}
