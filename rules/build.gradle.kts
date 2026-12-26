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
    System.getProperty("siklik")?.let { systemProperty("siklik", it) }
    System.getProperty("kurallar")?.let { systemProperty("kurallar", it) }
    System.getProperty("adim")?.let { systemProperty("adim", it) }
    System.getProperty("model")?.let { systemProperty("model", it) }
    // ExplanationTest uygulama kaynaklarındaki metinleri de tarar: onlar değişince test yeniden çalışsın.
    inputs.dir(rootProject.file("app/src/main")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.file("fixtures")).withPathSensitivity(PathSensitivity.RELATIVE)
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
            limit { counter = "LINE"; minimum = "0.88".toBigDecimal() }
            limit { counter = "BRANCH"; minimum = "0.7".toBigDecimal() }
        }
    }
}
