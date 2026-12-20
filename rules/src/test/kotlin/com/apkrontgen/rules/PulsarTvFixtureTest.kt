package com.apkrontgen.rules

import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Referans örnek: "Pulsar TV" (com.pulsartv.app.debug, 2.1.0).
 * İkili APK repoya GİRMEZ (değişmez kural 8); test, ondan çıkarılmış fixtures/pulsartv/pulsartv.facts.json ile çalışır.
 * Fikstür henüz yoksa test ATLANIR (raporda "skipped" görünür).
 *
 * Kapsam sürüme göre genişler: V1 manifest/imza/izin, V2 kod ve adresler, V3 takipçiler.
 */
class PulsarTvFixtureTest {
    private val path = "pulsartv/pulsartv.facts.json"

    private fun ids(): Set<String> {
        assumeTrue("Pulsar TV fikstürü henüz yok", Fixtures.file(path).exists())
        return Fixtures.findingIds(Fixtures.load(path))
    }

    @Test
    fun v1MustFind() {
        val ids = ids()
        for (id in listOf("SIG_DEBUG_CERT", "MAN_DEBUGGABLE", "PERM_INSTALL_PACKAGES", "PERM_AD_ID", "NET_CLEARTEXT"))
            assertTrue(id in ids, "Pulsar TV: bulunmalıydı $id (bulunanlar: $ids)")
    }

    @Test
    fun v1MustNotFind() {
        val ids = ids()
        for (id in listOf("PERM_SMS", "PERM_CONTACTS", "PERM_LOCATION", "PERM_BACKGROUND_LOCATION", "COMP_ACCESSIBILITY"))
            assertTrue(id !in ids, "Pulsar TV: yanlış pozitif $id")
    }
}
