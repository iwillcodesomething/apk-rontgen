package com.apkrontgen.core

import com.apkrontgen.core.axml.AxmlParser
import com.apkrontgen.core.dex.CodeExtractor
import com.apkrontgen.core.fuzz.Fuzz
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * V23: bozuk ve kasıtlı bozulmuş girdiler. CI'da kısa bir koşu (her derlemede farklı değil, sabit tohum);
 * uzun koşu: ./gradlew :core-analysis:fuzz --args="<apk-klasörü> 40000 7".
 */
class DayaniklilikTest {
    private val seeds = File(javaClass.getResource("/apks/temiz.apk")!!.toURI()).parentFile.listFiles { f -> f.name.endsWith(".apk") }!!.sorted()
    private val work = Files.createTempDirectory("fuzz").toFile()

    @Test
    fun randomCorruptionNeverCrashesOrHangs() {
        val r = Fuzz(seeds, seed = 42, timeoutMs = 5_000, work = work).run(1_200)
        assertTrue(r.failures.isEmpty(), r.failures.joinToString("\n") { "${it.target} #${it.iteration}: ${it.kind} ${it.message}" })
    }

    @Test
    fun craftedHostileInputsHandled() {
        Fuzz.crafted(File(work, "ozel"), seeds.first()).forEach { (name, f) ->
            val t0 = System.currentTimeMillis()
            val res = runCatching { ApkAnalyzer.analyze(f) }
            val ms = System.currentTimeMillis() - t0
            val err = res.exceptionOrNull()
            assertTrue(err == null || err is Exception, "$name: $err")
            assertTrue(ms < 15_000, "$name: $ms ms")
        }
    }

    @Test
    fun deepManifestDoesNotOverflowStack() {
        val xml = AxmlParser.parse(Fuzz.deepAxml(200_000))
        // Ağaç üzerinde yürümek (izin, bileşen arama) yığını taşırmamalı.
        assertTrue(xml.walk().count() in 200..300)
    }

    @Test
    fun selfReferencingDexCodeIsBounded() {
        // classes.dex'i olduğu gibi al, birkaç bin kez bozup her birinin 2 s altında bittiğini doğrula (iş bütçesi).
        val dex = java.util.zip.ZipFile(seeds.first()).use { z -> z.getInputStream(z.getEntry("classes.dex")).readBytes() }
        val fz = Fuzz(seeds, seed = 9, work = work)
        repeat(500) {
            val b = fz.mutate(dex)
            val t0 = System.nanoTime()
            runCatching { CodeExtractor().apply { addDex("classes.dex", b) }.build() }
            assertTrue((System.nanoTime() - t0) / 1_000_000 < 2_000)
        }
    }
}
