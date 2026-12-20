package com.apkrontgen.cleaner.tools

import com.apkrontgen.cleaner.ApkCleaner
import com.apkrontgen.cleaner.CleanPlanner
import com.apkrontgen.cleaner.SigningKey
import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.rules.ClasspathRuleSource
import com.apkrontgen.rules.ReportBuilder
import com.apkrontgen.rules.RuleSet
import java.io.File
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

/**
 * Geliştirici aracı: ./gradlew :cleaner:clean --args="<apk> <çıktı-klasörü> <p12> <parola>"
 * Önerilen (varsayılan açık) değişikliklerle temiz kopya üretir, önce/sonra puanını yazar.
 * Gerçek APK'ler yalnızca yerelde işlenir; çıktı repoya konmaz.
 */
fun main(args: Array<String>) {
    require(args.size >= 4) { "Kullanım: <apk> <çıktı-klasörü> <p12> <parola>" }
    val apk = File(args[0])
    val rs = RuleSet.load(ClasspathRuleSource)
    val before = ReportBuilder.build(ApkAnalyzer.analyze(apk, apk.name).facts, rs)
    val ks = KeyStore.getInstance("PKCS12")
    File(args[2]).inputStream().use { ks.load(it, args[3].toCharArray()) }
    val alias = ks.aliases().nextElement()
    val key = SigningKey(ks.getKey(alias, args[3].toCharArray()) as PrivateKey, listOf(ks.getCertificate(alias) as X509Certificate))
    val options = CleanPlanner.plan(before, rs.trackerList)
    options.forEach { println((if (it.defaultOn) "[x] " else "[ ] ") + it.title + " — " + it.reason) }
    val result = ApkCleaner.clean(apk, options.filter { it.defaultOn }, key, File(args[1]))
    val after = com.apkrontgen.cleaner.CleanRescan.report(result, result.output.name, rs)
    println("Değişiklikler:"); result.changes.forEach { println("  - $it") }
    println("Puan: ${before.score} (${before.level}) → ${after.score} (${after.level})")
    println("Kalan bulgular: " + after.findings.joinToString { it.ruleId + "(" + it.weight + ")" })
    println("Katkılar: " + after.contributions.joinToString { it.toString() })
    println("Çıktı: ${result.output.absolutePath}")
}
