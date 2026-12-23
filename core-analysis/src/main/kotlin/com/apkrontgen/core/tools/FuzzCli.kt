package com.apkrontgen.core.tools

import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.core.fuzz.Fuzz
import java.io.File
import kotlin.system.exitProcess

/** ./gradlew :core-analysis:fuzz --args="<tohum-apk-klasörü> <tekrar> [tohum] [çalışma-klasörü]" */
fun main(args: Array<String>) {
    if (args.firstOrNull() == "tek") return tek(args[1], File(args[2]))
    val seeds = File(args.getOrElse(0) { "core-analysis/src/test/resources/apks" }).listFiles { f -> f.name.endsWith(".apk") }!!.sorted()
    val n = args.getOrElse(1) { "2000" }.toInt()
    val seed = args.getOrElse(2) { "1" }.toLong()
    val work = File(args.getOrElse(3) { System.getProperty("java.io.tmpdir") + "/apk-rontgen-fuzz" })
    val t0 = System.currentTimeMillis()
    val r = Fuzz(seeds, seed, work = work).run(n)
    println("Rastgele: ${r.runs} girdi ${r.byTarget}, ${(System.currentTimeMillis() - t0) / 1000} s, en yavaş ${r.slowestMs} ms, hata ${r.failures.size}")
    r.failures.take(30).forEach { println("  HATA ${it.target} #${it.iteration}: ${it.kind} ${it.message.take(160)} → ${it.input}") }
    var craftedBad = 0
    Fuzz.crafted(File(work, "ozel"), seeds.first()).forEach { (name, f) ->
        val s = System.currentTimeMillis()
        val res = runCatching { ApkAnalyzer.analyze(f) }
        val ms = System.currentTimeMillis() - s
        val err = res.exceptionOrNull()
        if (err != null && err !is Exception) craftedBad++
        println("Özel girdi $name (${f.length() / 1024} KB): ${ms} ms, " + (err?.let { "${it::class.java.simpleName}: ${it.message?.take(120)}" }
            ?: res.getOrNull()!!.facts.let { "tamam, uyarı ${it.extractionWarnings.size}: ${it.extractionWarnings.take(2)}" }))
    }
    if (r.failures.isNotEmpty() || craftedBad > 0) exitProcess(1)
}

/** Tek bir hatalı girdiyi yeniden çalıştırır; 5 s sonra yığın dökümü basar. */
private fun tek(target: String, f: File) {
    val b = f.readBytes()
    val th = Thread {
        val t0 = System.currentTimeMillis()
        val r = runCatching {
            when (target) {
                "manifest" -> com.apkrontgen.core.axml.AxmlParser.parse(b)
                "arsc" -> com.apkrontgen.core.arsc.ArscTable.parse(b).allStrings().count()
                "dex" -> com.apkrontgen.core.dex.CodeExtractor().apply { addDex("classes.dex", b) }.build()
                else -> ApkAnalyzer.analyze(f)
            }
        }
        println("bitti ${System.currentTimeMillis() - t0} ms: ${r.exceptionOrNull()}")
    }
    th.isDaemon = true; th.start(); th.join(5000)
    if (th.isAlive) { println("TAKILDI:"); th.stackTrace.take(25).forEach { println("  at $it") } }
}
