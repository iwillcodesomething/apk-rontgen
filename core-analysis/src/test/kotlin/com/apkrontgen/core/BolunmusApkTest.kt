package com.apkrontgen.core

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V24: kurulu uygulamanın parça APK'leri ve APKS/XAPK paketleri. */
class BolunmusApkTest {
    private val dir = Files.createTempDirectory("bolunmus").toFile()
    private fun bundle(name: String, parts: Map<String, File>): File = File(dir, name).also { f ->
        ZipOutputStream(f.outputStream()).use { z -> parts.forEach { (n, src) -> z.putNextEntry(ZipEntry(n)); z.write(src.readBytes()); z.closeEntry() } }
    }

    @Test
    fun splitDexIsScanned() {
        val base = ApkAnalyzer.analyze(TestApks.file("temiz")).facts
        val split = File(dir, "split_ozellik.apk").apply { writeBytes(TestApks.file("tehlikeli").readBytes()) }
        val withSplit = ApkAnalyzer.analyze(TestApks.file("temiz"), "temiz.apk", listOf(split)).facts
        assertEquals(listOf("split_ozellik.apk"), withSplit.archive.splits)
        assertTrue(withSplit.code!!.dexFiles > base.code!!.dexFiles)
        val baseApis = base.code!!.apiCalls.map { it.value }.toSet()
        assertTrue(withSplit.code!!.apiCalls.any { it.value !in baseApis }, "parçadaki DEX'in API çağrıları eklenmeli")
    }

    @Test
    fun differentSignerInSplitIsWarned() {
        val split = File(dir, "split_baska.apk").apply { writeBytes(TestApks.file("riskli").readBytes()) }
        val f = ApkAnalyzer.analyze(TestApks.file("temiz"), "temiz.apk", listOf(split)).facts
        assertTrue(f.extractionWarnings.any { "farklı bir anahtarla" in it || "different key" in it }, f.extractionWarnings.toString())
        val same = File(dir, "split_ayni.apk").apply { writeBytes(TestApks.file("tehlikeli").readBytes()) }
        val g = ApkAnalyzer.analyze(TestApks.file("temiz"), "temiz.apk", listOf(same)).facts
        assertTrue(g.extractionWarnings.none { "farklı bir anahtarla" in it || "different key" in it })
    }

    @Test
    fun apksBundleIsUnpacked() {
        val b = bundle("uygulama.apks", mapOf("base.apk" to TestApks.file("temiz"), "split_config.arm64_v8a.apk" to TestApks.file("tehlikeli")))
        val f = ApkAnalyzer.analyze(b).facts
        assertEquals("uygulama.apks", f.source.fileName)
        assertEquals(ApkAnalyzer.analyze(TestApks.file("temiz")).facts.manifest.packageName, f.manifest.packageName)
        assertEquals(1, f.archive.splits.size)
        // Geçici klasör temizlenmiş olmalı.
        assertTrue(File(System.getProperty("java.io.tmpdir")).listFiles { x -> x.name.startsWith("apk-rontgen-paket-") }.isNullOrEmpty())
    }

    @Test
    fun xapkWithoutBaseNameUsesNonConfigApk() {
        val b = bundle("oyun.xapk", mapOf("config.tr.apk" to TestApks.file("tehlikeli"), "com.ornek.oyun.apk" to TestApks.file("temiz")))
        val f = ApkAnalyzer.analyze(b).facts
        assertEquals(ApkAnalyzer.analyze(TestApks.file("temiz")).facts.manifest.packageName, f.manifest.packageName)
    }
}
