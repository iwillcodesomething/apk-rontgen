package com.apkrontgen.rules

import com.apkrontgen.core.model.CodeRef
import com.apkrontgen.core.model.UsesPermission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VersionDiffTest {
    private val v1Facts = Fixtures.load("sentetik/riskli.facts.json")

    /** Sentetik "yeni sürüm": yeni izin + yeni adres + farklı imzalayan + yeni takipçi paketi. */
    private val v2Facts = v1Facts.copy(
        manifest = v1Facts.manifest.copy(
            versionCode = (v1Facts.manifest.versionCode ?: 1) + 1,
            usesPermissions = v1Facts.manifest.usesPermissions + UsesPermission("android.permission.READ_CONTACTS"),
        ),
        signing = v1Facts.signing.copy(certificates = v1Facts.signing.certificates.map { it.copy(sha256 = "00".repeat(32)) }),
        code = v1Facts.code!!.copy(
            urls = v1Facts.code!!.urls + CodeRef("http://yeni-sunucu.invalid:8088/api", listOf("com.example.riskli.MainActivity"), 1),
        ),
        source = v1Facts.source.copy(sha256 = "11".repeat(32)),
    )

    private fun summary(f: com.apkrontgen.core.model.ApkFacts, t: Long) = ScanSummary.of(ReportBuilder.build(f, Fixtures.ruleSet), t)

    @Test
    fun detectsNewPermissionHostAndSignature() {
        val d = VersionDiff.compare(summary(v1Facts, 1), summary(v2Facts, 2))
        assertTrue(d.signatureChanged)
        assertTrue(d.warnings.first().startsWith("İmzalayan değişti"), "İmza uyarısı ilk sırada olmalı: ${d.warnings}")
        assertEquals(listOf("android.permission.READ_CONTACTS"), d.addedPermissions)
        assertEquals(listOf("yeni-sunucu.invalid:8088"), d.addedHosts)
        assertTrue("PERM_CONTACTS" in d.addedFindings, "${d.addedFindings}")
        assertFalse(d.downgrade)
        assertTrue(d.hasChanges)
        assertTrue(d.scoreDelta >= 0)
    }

    @Test
    fun sameVersionNoChanges() {
        val d = VersionDiff.compare(summary(v1Facts, 1), summary(v1Facts, 2))
        assertFalse(d.hasChanges)
        assertTrue(d.warnings.isEmpty())
        assertTrue(d.sameFile)
    }

    @Test
    fun downgradeIsWarned() {
        val d = VersionDiff.compare(summary(v2Facts, 1), summary(v1Facts, 2))
        assertTrue(d.downgrade)
        assertTrue(d.warnings.any { it.startsWith("Sürüm numarası düşmüş") })
        assertEquals(listOf("android.permission.READ_CONTACTS"), d.removedPermissions)
    }

    @Test
    fun summaryRoundTripsAsJson() {
        val s = summary(v1Facts, 5)
        val json = RuleJson.json.encodeToString(ScanSummary.serializer(), s)
        assertEquals(s, RuleJson.json.decodeFromString(ScanSummary.serializer(), json))
        assertEquals("node19.ornek-sunucu.invalid:61151", ScanSummary.hostOf("http://node19.ornek-sunucu.invalid:61151/panel"))
    }
}
