package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * V12 regresyon: Ekrem'in S25+'ta 1.0.0 ile aldığı raporlardan yeniden kurulan olgular (fixtures/gercek, ikili dosya yok).
 * 1.0.0 puanları: Amazon 93, 1000Kitap 86, 112 Acil 74. Beklenen: zararlı belirtisi olmayan bu uygulamalar Düşük–Orta.
 */
class RealAppFixtureTest {
    private fun report(name: String, ctx: ScanContext = ScanContext()) = ReportBuilder.build(Fixtures.load("gercek/$name.facts.json"), Fixtures.ruleSet, ctx)
    private val names = listOf("amazon-shopping-32.21", "1000kitap-2.47.3", "112-acil-1.2.0")

    @Test
    fun normalAppsAreLowOrMedium() {
        for (n in names) {
            val r = report(n)
            assertTrue(r.level <= RiskLevel.MEDIUM, "$n: ${r.score} ${r.level}")
        }
    }

    @Test
    fun noIsolationOrDenyAdviceWithoutMaliciousSigns() {
        for (n in names) {
            val v = report(n).verdict!!
            assertFalse(v.suggestIsolation, n)
            assertTrue(v.permissionsToDeny.isEmpty(), n)
            assertTrue(v.steps.none { "yalıtılmış" in it || "resmi mağaza" in it }, "$n: ${v.steps}")
        }
    }

    @Test
    fun installSourceNeverChangesScore() {
        for (n in names) {
            val file = report(n)
            val play = report(n, ScanContext(installed = true, installerPackage = "com.android.vending"))
            val sideload = report(n, ScanContext(installed = true, installerPackage = "com.google.android.packageinstaller"))
            assertEquals(file.score, play.score, n)
            assertEquals(file.score, sideload.score, n)
            assertTrue(play.installSourceNote!!.contains("Google Play"), n)
        }
    }

    @Test
    fun libraryCodeIsNotAppBehaviour() {
        val kitap = report("1000kitap-2.47.3").findings.associateBy { it.ruleId }
        // Sentry RootChecker, commons-io, React Native: kütüphane. Yalnız uygulamanın kendi kodu (com.amazon.a.a, Amazon Appstore SDK) kalır.
        assertTrue("CODE_ROOT_SEARCH" !in kitap, "Sentry RootChecker root araması sayılmamalı")
        assertTrue(kitap["CODE_EXEC"]?.evidence.orEmpty().none { e -> e.detail.orEmpty().contains("io.sentry") || e.detail.orEmpty().contains("org.apache.commons") })
        // React Native geliştirici sunucusu şablonları ve dashif.org şema adresleri şifresiz adres sayılmaz.
        assertTrue("NET_HTTP_URLS" !in kitap, "${kitap["NET_HTTP_URLS"]?.evidence}")
        // Firebase yapılandırma adresi (resources.arsc) uzaktan güncelleme kaynağı sayılmaz.
        assertTrue("CODE_UPDATE_SOURCE" !in kitap)
        val amazon = report("amazon-shopping-32.21").findings.associateBy { it.ruleId }
        val dyn = amazon.getValue("CODE_DYNAMIC_LOADING").evidence.joinToString { it.detail.orEmpty() }
        assertFalse("interactivemedia" in dyn || "dynamite" in dyn, dyn)
        assertTrue("SecondDexEntry" in dyn, "Uygulamanın kendi kod yükleyicisi kanıt olarak kalmalı: $dyn")
    }

    @Test
    fun callPhoneIsNotCallLog() {
        val ids = report("112-acil-1.2.0").findings.map { it.ruleId }.toSet()
        assertTrue("PERM_CALL_LOG" !in ids)
        assertTrue("PERM_CALL_PHONE" in ids)
    }

    @Test
    fun maliciousStillDetected() {
        // V31: "tehlikeli" aynı sınıfta su komutu + dış kod yükleme taşıyor → root yükleyici kalıbı.
        val t = ReportBuilder.build(Fixtures.load("sentetik/tehlikeli.facts.json"), Fixtures.ruleSet)
        assertTrue(t.level >= RiskLevel.HIGH && t.patterns.any { it.id == "PAT_ROOT_LOADER" }, "${t.score} ${t.patterns}")
        val r = ReportBuilder.build(Fixtures.load("sentetik/riskli.facts.json"), Fixtures.ruleSet)
        assertTrue(r.level >= RiskLevel.HIGH, "${r.score}")
    }

    @Test
    fun privacyNotesAloneStayLow() {
        // Yalnızca gizlilik notu olan bir uygulama (ör. 1000Kitap, 112) en fazla Düşük.
        assertEquals(RiskLevel.LOW, report("112-acil-1.2.0").level)
        assertTrue(report("112-acil-1.2.0").indicators.isEmpty())
    }
}
