package com.apkrontgen.core

import com.apkrontgen.core.model.ComponentKind
import com.apkrontgen.core.model.FactsJson
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ApkAnalyzerTest {
    private val riskli = ApkAnalyzer.analyze(TestApks.file("riskli")).facts
    private val temiz = ApkAnalyzer.analyze(TestApks.file("temiz")).facts
    private val tehlikeli = ApkAnalyzer.analyze(TestApks.file("tehlikeli")).facts

    @Test
    fun manifestBasics() {
        assertEquals("com.example.riskli", riskli.manifest.packageName)
        assertEquals(7L, riskli.manifest.versionCode)
        assertEquals("1.2.3", riskli.manifest.versionName)
        assertEquals(21, riskli.manifest.minSdk)
        assertEquals(34, riskli.manifest.targetSdk)
        // @string/app_name resources.arsc üzerinden çözülmeli
        assertEquals("Sentetik Riskli", riskli.manifest.label)
        assertEquals("com.example.riskli.RiskliApp", riskli.manifest.application.applicationClass)
    }

    @Test
    fun permissionsAndFlags() {
        val perms = riskli.manifest.usesPermissions.map { it.name }
        assertTrue("android.permission.REQUEST_INSTALL_PACKAGES" in perms)
        assertTrue("com.google.android.gms.permission.AD_ID" in perms)
        assertEquals(true, riskli.manifest.application.debuggable)
        assertEquals(true, riskli.manifest.application.usesCleartextTraffic)
        assertEquals(false, temiz.manifest.application.allowBackup)
        assertEquals(null, temiz.manifest.application.debuggable)
    }

    @Test
    fun networkSecurityConfigIsResolvedAndParsed() {
        val nsc = assertNotNull(riskli.networkSecurity)
        assertEquals("res/xml/network_security_config.xml", nsc.path)
        assertEquals(true, nsc.baseCleartextPermitted)
        assertEquals(listOf("ornek-sunucu.invalid"), nsc.cleartextDomains)
        assertTrue(nsc.trustsUserCertificates)
    }

    @Test
    fun componentsAndExportRules() {
        val c = tehlikeli.manifest.components.associateBy { it.name.substringAfterLast('.') }
        assertEquals(ComponentKind.SERVICE, c.getValue("ErisimServisi").kind)
        assertEquals("android.permission.BIND_ACCESSIBILITY_SERVICE", c.getValue("ErisimServisi").permission)
        // targetSdk 22 ≥ 17: exported yazılmamış provider dışa kapalıdır
        assertFalse(c.getValue("AcikSaglayici").exported)
        // intent-filter'lı ve exported yazılmamış ekran dışa açıktır
        assertTrue(c.getValue("MainActivity").exported)
    }

    @Test
    fun signatures() {
        assertTrue(riskli.signing.verified)
        assertEquals(listOf(1, 2), riskli.signing.schemes)
        assertTrue(riskli.signing.certificates.single().subject.contains("CN=Android Debug"))
        assertEquals(listOf(2, 3), temiz.signing.schemes)
        assertEquals(listOf(1), tehlikeli.signing.schemes)
    }

    @Test
    fun syntheticFixturesMatchExtractor() {
        // fixtures/sentetik/*.facts.json, çıkarıcının ürettiğiyle aynı olmalı (fikstür formatı kararlı).
        for ((name, facts) in listOf("riskli" to riskli, "temiz" to temiz, "tehlikeli" to tehlikeli)) {
            val file = File(TestApks.fixturesDir, "sentetik/$name.facts.json")
            val expected = FactsJson.decode(file.readText())
            assertEquals(expected, facts.copy(source = facts.source.copy(fileName = "$name.apk")), "Fikstür farklı: $name")
        }
    }

    @Test
    fun tamperedApkIsNotVerified() {
        val src = TestApks.file("temiz")
        val tmp = File.createTempFile("bozuk", ".apk")
        try {
            val bytes = src.readBytes()
            // İmzalı alanın ortasında bir bayt değiştir (ZIP yapısı bozulmadan imza bozulsun).
            val i = bytes.size / 3
            bytes[i] = (bytes[i].toInt() xor 0x01).toByte()
            tmp.writeBytes(bytes)
            val facts = runCatching { ApkAnalyzer.analyze(tmp).facts }.getOrNull()
            if (facts != null) assertFalse(facts.signing.verified)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun notAnApkDoesNotCrashWithUnexpectedError() {
        val tmp = File.createTempFile("cop", ".apk")
        try {
            tmp.writeBytes(ByteArray(1000) { (it * 31).toByte() })
            val e = runCatching { ApkAnalyzer.analyze(tmp) }.exceptionOrNull()
            assertTrue(e is java.util.zip.ZipException || e is java.io.IOException, "Beklenmeyen hata: $e")
        } finally {
            tmp.delete()
        }
    }
}
