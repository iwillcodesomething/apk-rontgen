package com.apkrontgen.cleaner

import com.android.apksig.ApkVerifier
import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.rules.ClasspathRuleSource
import com.apkrontgen.rules.ReportBuilder
import com.apkrontgen.rules.RuleSet
import java.io.File
import java.nio.file.Files
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CleanerTest {
    private val ruleSet by lazy { RuleSet.load(ClasspathRuleSource) }
    private fun apk(name: String) = File(System.getProperty("test.apks.dir"), "$name.apk")

    /** JVM testlerinde repodaki test anahtarı; cihazda Android Keystore'da üretilen yerel anahtar kullanılır. */
    private val key: SigningKey by lazy {
        val ks = KeyStore.getInstance("PKCS12")
        File(System.getProperty("repo.dir"), "signing/test-imza.p12").inputStream().use { ks.load(it, "apkrontgen-test".toCharArray()) }
        val alias = ks.aliases().nextElement()
        SigningKey(ks.getKey(alias, "apkrontgen-test".toCharArray()) as PrivateKey, listOf(ks.getCertificate(alias) as X509Certificate))
    }

    private fun report(f: File) = ReportBuilder.build(ApkAnalyzer.analyze(f, f.name).facts, ruleSet)

    @Test
    fun riskliBeforeAfter() {
        val before = report(apk("riskli"))
        val options = CleanPlanner.plan(before, ruleSet.trackerList)
        val ids = options.map { it.id }.toSet()
        for (id in listOf("perm:android.permission.REQUEST_INSTALL_PACKAGES", "perm:com.google.android.gms.permission.AD_ID", "debuggable", "allowBackup", "cleartext", "optout", "dex:JS_BRIDGE", "dex:INSTALL"))
            assertTrue(id in ids, "Seçenek bekleniyordu: $id ($ids)")
        assertTrue("perm:android.permission.INTERNET" !in ids)

        val work = Files.createTempDirectory("temiz").toFile()
        val result = ApkCleaner.clean(apk("riskli"), options.filter { it.defaultOn }, key, work)
        assertTrue(result.changes.any { it.contains("REQUEST_INSTALL_PACKAGES") }, "${result.changes}")

        // İmza geçerli olmalı.
        val v = ApkVerifier.Builder(result.output).build().verify()
        assertTrue(v.isVerified, "İmza doğrulanmadı: ${v.errors}")

        val after = CleanRescan.report(result, "riskli-temiz.apk", ruleSet)
        val m = after.facts.manifest
        val perms = m.usesPermissions.map { it.name }
        assertFalse("android.permission.REQUEST_INSTALL_PACKAGES" in perms)
        assertFalse("com.google.android.gms.permission.AD_ID" in perms)
        assertTrue("android.permission.INTERNET" in perms)
        assertEquals(false, m.application.debuggable)
        assertEquals(false, m.application.allowBackup)
        assertEquals(false, m.application.usesCleartextTraffic)
        // Uygulamanın sınıfları korunur; derin temizlikte yalnızca etkisiz sarmalayıcı sınıfı eklenir.
        assertEquals((before.facts.code?.classCount ?: 0) + 1, after.facts.code?.classCount, "Yalnızca sarmalayıcı eklenmeli")
        val afterIds = after.findings.map { it.ruleId }.toSet()
        for (id in listOf("PERM_INSTALL_PACKAGES", "PERM_AD_ID", "MAN_DEBUGGABLE", "SIG_DEBUG_CERT"))
            assertTrue(id !in afterIds, "Temiz kopyada kalmamalıydı: $id")
        assertTrue(after.score < before.score, "Puan düşmeliydi: ${before.score} → ${after.score}")
        assertTrue("WEB_JS_BRIDGE" !in afterIds, "JS köprüsü etkisizleşmeliydi")
        assertTrue(result.changes.any { it.contains("AppUpdateManager.installApk") }, "${result.changes}")
        java.io.File("/tmp/riskli-temiz.apk").writeBytes(result.output.readBytes())
        println("riskli: ${before.score} (${before.level}) → ${after.score} (${after.level}); değişiklik: ${result.changes.size}")
        work.deleteRecursively()
    }

    @Test
    fun noOptionsMeansNoCopy() {
        val work = Files.createTempDirectory("temiz").toFile()
        val e = runCatching { ApkCleaner.clean(apk("temiz"), emptyList(), key, work) }.exceptionOrNull()
        assertTrue(e is CleanException)
        work.deleteRecursively()
    }

    @Test
    fun tehlikeliDangerousComponentsDisabled() {
        val before = report(apk("tehlikeli"))
        val options = CleanPlanner.plan(before, ruleSet.trackerList)
        val work = Files.createTempDirectory("temiz").toFile()
        val result = ApkCleaner.clean(apk("tehlikeli"), options.filter { it.defaultOn }, key, work)
        val after = CleanRescan.report(result, "tehlikeli-temiz.apk", ruleSet)
        assertTrue(ApkVerifier.Builder(result.output).build().verify().isVerified)
        assertTrue(result.deep, "Derin temizlik yapılmalıydı")
        val ids = after.findings.map { it.ruleId }.toSet()
        for (id in listOf("CODE_EXEC", "CODE_DYNAMIC_LOADING", "CODE_SMS_SEND", "COMP_ACCESSIBILITY", "PERM_SMS"))
            assertTrue(id !in ids, "Derin temizlikten sonra kalmamalıydı: $id (${ids})")
        // V30: kanıt kapısı nedeniyle iki puan da Orta sınırında olabilir; risk ağırlığı toplamı düşmeli, puan artmamalı.
        assertTrue(after.score <= before.score)
        assertTrue(after.findings.sumOf { it.weight } < before.findings.sumOf { it.weight })
        println("tehlikeli: ${before.score} → ${after.score}; kalan: $ids")
        result.changes.forEach { println("  - $it") }
        java.io.File("/tmp/tehlikeli-temiz.apk").writeBytes(result.output.readBytes())
        work.deleteRecursively()
    }
}
