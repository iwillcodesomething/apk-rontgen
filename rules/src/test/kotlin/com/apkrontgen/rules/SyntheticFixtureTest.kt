package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SyntheticFixtureTest {
    @Test
    fun riskli() {
        val ids = Fixtures.findingIds(Fixtures.load("sentetik/riskli.facts.json"))
        for (id in listOf("SIG_DEBUG_CERT", "MAN_DEBUGGABLE", "PERM_INSTALL_PACKAGES", "PERM_AD_ID", "NET_CLEARTEXT", "NET_USER_CERTS", "EXP_UNPROTECTED"))
            assertTrue(id in ids, "Bulunmalıydı: $id (bulunanlar: $ids)")
        for (id in listOf("PERM_SMS", "PERM_CONTACTS", "PERM_LOCATION", "COMP_ACCESSIBILITY", "SIG_NOT_VERIFIED"))
            assertTrue(id !in ids, "Yanlış pozitif: $id")
    }

    @Test
    fun riskliEvidenceIsConcrete() {
        val findings = Fixtures.ruleSet.engine.evaluate(Fixtures.load("sentetik/riskli.facts.json")).associateBy { it.ruleId }
        assertEquals("android.permission.REQUEST_INSTALL_PACKAGES", findings.getValue("PERM_INSTALL_PACKAGES").evidence.single().value)
        assertEquals("android:debuggable=true", findings.getValue("MAN_DEBUGGABLE").evidence.single().value)
        assertTrue(findings.getValue("NET_CLEARTEXT").evidence.any { it.value == "ornek-sunucu.invalid" })
        val exp = findings.getValue("EXP_UNPROTECTED").evidence.map { it.value }.toSet()
        assertEquals(setOf("com.example.riskli.GuncellemeServisi", "com.example.riskli.AcilisAlici"), exp)
    }

    @Test
    fun riskliCode() {
        val findings = Fixtures.ruleSet.engine.evaluate(Fixtures.load("sentetik/riskli.facts.json")).associateBy { it.ruleId }
        for (id in listOf("CODE_REMOTE_INSTALL", "CODE_UPDATE_SOURCE", "WEB_JS_BRIDGE", "NET_HTTP_URLS", "NET_IP_PORT", "NET_IPTV_PANEL"))
            assertTrue(id in findings, "Bulunmalıydı: $id (bulunanlar: ${findings.keys})")
        // DexClassLoader yalnızca bilinen kütüphane (gms.dynamite) içinde: yanlış pozitif olmamalı.
        assertTrue("CODE_DYNAMIC_LOADING" !in findings)
        assertTrue("CODE_EXEC" !in findings && "CODE_SMS_SEND" !in findings)
        val install = findings.getValue("CODE_REMOTE_INSTALL").evidence.map { it.value }
        assertTrue("com.example.riskli.update.AppUpdateManager.installApk" in install, "Kanıt: $install")
        assertTrue(findings.getValue("NET_IP_PORT").evidence.any { it.value.contains(":61151") })
    }

    @Test
    fun riskliTrackers() {
        val facts = Fixtures.load("sentetik/riskli.facts.json")
        val trackers = Fixtures.ruleSet.engine.detectTrackers(facts).map { it.id }.toSet()
        assertEquals(setOf("firebase_analytics", "mixpanel"), trackers)
        // Reklam kimliği istemcisi (gms.ads.identifier) AdMob sayılmamalı.
        assertTrue("admob" !in trackers)
        val ids = Fixtures.findingIds(facts)
        assertTrue("TRK_ANALYTICS" in ids && "TRK_AD_ID_CODE" in ids && "TRK_ADS" !in ids)
    }

    @Test
    fun tehlikeli() {
        val ids = Fixtures.findingIds(Fixtures.load("sentetik/tehlikeli.facts.json"))
        for (id in listOf(
            "PERM_SMS", "PERM_CONTACTS", "PERM_LOCATION", "PERM_MICROPHONE", "PERM_CAMERA", "PERM_OVERLAY", "PERM_CALL_LOG",
            "COMP_ACCESSIBILITY", "COMP_DEVICE_ADMIN", "COMP_NOTIFICATION_LISTENER", "SIG_V1_ONLY", "SDK_TARGET_VERY_OLD",
            "CODE_DYNAMIC_LOADING", "CODE_EXEC", "CODE_ROOT_SEARCH", "CODE_SMS_SEND", "BLIND_PACKER", "BLIND_NATIVE",
        )) assertTrue(id in ids, "Bulunmalıydı: $id (bulunanlar: $ids)")
        assertTrue("SDK_TARGET_OLD" !in ids)
        val report = ReportBuilder.build(Fixtures.load("sentetik/tehlikeli.facts.json"), Fixtures.ruleSet)
        // V30: kötü niyet işareti yok → kanıt kapısı Orta (bulguların hepsi yine raporda).
        assertEquals(RiskLevel.MEDIUM, report.level)
    }

    @Test
    fun temizHasNoMediumOrHigherFindings() {
        val facts = Fixtures.load("sentetik/temiz.facts.json")
        val findings = Fixtures.ruleSet.engine.evaluate(facts)
        assertTrue(findings.none { it.severity >= Severity.MEDIUM }, "Temiz örnekte: ${findings.map { it.ruleId }}")
        assertTrue(findings.none { it.ruleId.startsWith("CODE_") || it.ruleId.startsWith("NET_") }, "Temiz örnekte: ${findings.map { it.ruleId }}")
        assertEquals(RiskLevel.LOW, ReportBuilder.build(facts, Fixtures.ruleSet).level)
    }

    @Test
    fun reportAlwaysCarriesLimitations() {
        val report = ReportBuilder.build(Fixtures.load("sentetik/temiz.facts.json"), Fixtures.ruleSet)
        assertTrue(report.limitations.any { "zararsız olduğunu kanıtlamaz" in it })
    }
}
