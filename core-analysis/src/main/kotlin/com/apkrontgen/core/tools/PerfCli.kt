package com.apkrontgen.core.tools

import com.apkrontgen.core.ApkAnalyzer
import java.io.File
import java.lang.management.ManagementFactory

/**
 * V24: büyük APK'larda tarama süresi ve bellek ölçümü.
 * ./gradlew :core-analysis:perf --args="<apk>..." [-PperfHeap=256m]
 * Her APK 3 kez taranır (ilki ısınma); süre ve tepe ek yığın kullanımı yazılır.
 */
fun main(args: Array<String>) {
    val mem = ManagementFactory.getMemoryMXBean()
    println("Yığın sınırı: ${Runtime.getRuntime().maxMemory() / (1 shl 20)} MB")
    for (path in args) {
        val f = File(path)
        val times = mutableListOf<Long>(); var peak = 0L
        var dexes = 0; var classes = 0
        repeat(3) { run ->
            System.gc()
            val base = mem.heapMemoryUsage.used
            var stop = false
            var top = base
            val sampler = Thread { while (!stop) { top = maxOf(top, mem.heapMemoryUsage.used); Thread.sleep(5) } }.apply { isDaemon = true; start() }
            val t0 = System.nanoTime()
            val r = runCatching { ApkAnalyzer.analyze(f) }
            times += (System.nanoTime() - t0) / 1_000_000
            stop = true; sampler.join()
            peak = maxOf(peak, top - base)
            r.exceptionOrNull()?.let { e -> println("  HATA: ${e::class.java.simpleName}: ${e.message}") }
            r.getOrNull()?.facts?.let { fa -> dexes = fa.code?.dexFiles ?: 0; classes = fa.code?.classCount ?: 0; if (run == 0) fa.extractionWarnings.forEach { w -> println("  uyarı: $w") } }
        }
        println("${f.name}: ${f.length() / (1 shl 20)} MB, $dexes DEX, $classes sınıf · süre ${times.joinToString(" / ")} ms · tepe ek yığın ~${peak / (1 shl 20)} MB")
    }
}
