package com.apkrontgen.cleaner

import com.apkrontgen.core.i18n.Tr
import java.io.File
import java.nio.file.Files
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** V26: temiz kopyanın hata yolları: okunur hata, yarım dosya bırakmama, iki dilde uyarılar. */
class CleanerHataTest {
    @AfterTest fun reset() { Tr.lang = "tr" }

    private val key: SigningKey by lazy {
        val ks = KeyStore.getInstance("PKCS12")
        File(System.getProperty("repo.dir"), "signing/test-imza.p12").inputStream().use { ks.load(it, "apkrontgen-test".toCharArray()) }
        val alias = ks.aliases().nextElement()
        SigningKey(ks.getKey(alias, "apkrontgen-test".toCharArray()) as PrivateKey, listOf(ks.getCertificate(alias) as X509Certificate))
    }
    private val opt = CleanOption("x", CleanOption.Kind.REMOVE_PERMISSION, "android.permission.READ_SMS", "SMS", "", "")

    private fun zip(vararg entries: Pair<String, ByteArray>): File =
        File.createTempFile("girdi", ".apk").apply {
            ZipOutputStream(outputStream()).use { z -> entries.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } }
            deleteOnExit()
        }

    private fun assertNoLeftovers(work: File) =
        assertTrue(work.listFiles().orEmpty().none { it.name == "imzasiz.tmp" }, work.listFiles()?.map { it.name }.toString())

    @Test
    fun missingManifest() {
        val work = Files.createTempDirectory("temiz").toFile()
        val e = assertFailsWith<CleanException> { ApkCleaner.clean(zip("classes.dex" to ByteArray(10)), listOf(opt), key, work) }
        assertTrue("AndroidManifest.xml" in e.message!!)
        assertNoLeftovers(work)
    }

    @Test
    fun notAZip() {
        val work = Files.createTempDirectory("temiz").toFile()
        val f = File.createTempFile("bozuk", ".apk").apply { writeText("bu bir zip değil"); deleteOnExit() }
        val e = assertFailsWith<CleanException> { ApkCleaner.clean(f, listOf(opt), key, work) }
        assertTrue(e.message!!.startsWith("Temiz kopya üretilemedi"), e.message)
        assertFalse(File(work, "temiz-kopya.apk").exists())
        assertNoLeftovers(work)
    }

    @Test
    fun garbageManifest() {
        val work = Files.createTempDirectory("temiz").toFile()
        assertFailsWith<CleanException> { ApkCleaner.clean(zip("AndroidManifest.xml" to ByteArray(64) { 7 }), listOf(opt), key, work) }
        assertNoLeftovers(work)
    }

    @Test
    fun warningsInBothLanguagesNeverClaimSafe() {
        val tr = ApkCleaner.WARNINGS
        Tr.lang = "en"
        val en = ApkCleaner.WARNINGS
        assertEquals(tr.size, en.size)
        assertTrue(tr.first().contains("tamamen güvenli değildir"))
        assertTrue(en.first().contains("not completely safe"))
        assertTrue(en.none { Regex("[çğıöşü]").containsMatchIn(it) })
    }
}
