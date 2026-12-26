package com.apkrontgen.rules

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** V26: tarama geçmişinin dosya düzeni (Android'den bağımsız). */
class HistoryRepositoryTest {
    private val root: File = Files.createTempDirectory("gecmis").toFile()
    @AfterTest fun cleanup() { root.deleteRecursively() }

    private val base: ScanSummary by lazy {
        ScanSummary.of(ReportBuilder.build(Fixtures.load("olcum-sdk/banka.facts.json"), Fixtures.ruleSet), 1_000)
    }
    private fun s(t: Long, sha: String = base.sha256, rules: String = base.rulesVersion, pkg: String = base.packageName, upd: Long? = null) =
        base.copy(scannedAt = t, sha256 = sha, rulesVersion = rules, packageName = pkg, installedUpdateTime = upd)

    @Test
    fun sameFileSameRulesNotRecordedTwice() {
        val r = HistoryRepository(root)
        r.record(s(1)); r.record(s(2))
        assertEquals(1, r.scans(base.packageName).size)
        r.record(s(3, rules = "9.9.9"))
        assertEquals(2, r.scans(base.packageName).size)
        assertEquals(3, r.scans(base.packageName).first().scannedAt)
    }

    @Test
    fun perPackageAndPackageCountCapped() {
        val r = HistoryRepository(root, maxPerPackage = 3, maxPackages = 2)
        (1..6L).forEach { r.record(s(it, sha = "h$it")) }
        assertEquals(listOf(6L, 5L, 4L), r.scans(base.packageName).map { it.scannedAt })
        r.record(s(10, pkg = "org.a")); r.record(s(11, pkg = "org.b"))
        assertEquals(setOf("org.a", "org.b"), r.latestPerPackage().map { it.packageName }.toSet())
    }

    @Test
    fun numericOrderNotTextOrder() {
        val r = HistoryRepository(root)
        r.record(s(999, sha = "a")); r.record(s(1000, sha = "b"))
        assertEquals(1000, r.scans(base.packageName).first().scannedAt)
        assertEquals(1000, r.latestPerPackage().first().scannedAt)
    }

    @Test
    fun sameMillisecondKeepsBoth() {
        val r = HistoryRepository(root)
        r.record(s(5, sha = "a")); r.record(s(5, sha = "b"))
        assertEquals(2, File(root, base.packageName).listFiles()!!.size)
    }

    @Test
    fun corruptRecordSkipped() {
        val r = HistoryRepository(root)
        r.record(s(1))
        File(File(root, base.packageName), "2.json").writeText("{bozuk")
        assertEquals(1, r.scans(base.packageName).size)
        assertEquals(1, r.latestPerPackage().size)
    }

    @Test
    fun hostilePackageNameStaysInsideRoot() {
        assertEquals("_..", HistoryRepository.safeName(".."))
        assertFalse("/" in HistoryRepository.safeName("../../etc"))
        val r = HistoryRepository(root)
        r.record(s(1, pkg = "../../kacis"))
        assertTrue(root.listFiles()!!.all { it.canonicalPath.startsWith(root.canonicalPath) })
        assertNull(r.record(s(2, pkg = "")))
    }

    @Test
    fun diffAndUpdateDetection() {
        val r = HistoryRepository(root)
        r.record(s(100, sha = "eski", upd = 50))
        assertNull(r.diffWithPrevious(s(200, sha = "eski")))
        assertNotNull(r.diffWithPrevious(s(200, sha = "yeni")))
        assertTrue(r.updatedSinceLastScan { null }.isEmpty())
        assertTrue(r.updatedSinceLastScan { 50 }.isEmpty())
        assertEquals(1, r.updatedSinceLastScan { 60 }.size)
        r.deletePackage(base.packageName)
        assertTrue(r.latestPerPackage().isEmpty())
        r.record(s(1)); r.clear()
        assertFalse(root.exists())
    }
}
