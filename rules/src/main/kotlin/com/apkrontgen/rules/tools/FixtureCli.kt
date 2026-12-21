package com.apkrontgen.rules.tools

import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.core.model.FactsJson
import java.io.File
import java.security.MessageDigest
import kotlin.system.exitProcess

/**
 * V11: APK klasöründen ölçüm fikstürü üretir. İkili dosya kopyalanmaz; yalnızca `<sha256>.facts.json`
 * (çıkarılan olgular) ve etiket dosyası yazılır (değişmez kural 8: zararlı APK repoya girmez).
 *   ./gradlew :rules:fixture --args="<apk-klasörü> <çıktı-klasörü> [--etiket MALICIOUS|RISKY|CLEAN] [--kaynak ad]"
 */
fun main(args: Array<String>) {
    if (args.size < 2) { System.err.println("Kullanım: fixture <apk-klasörü> <çıktı-klasörü> [--etiket MALICIOUS] [--kaynak ad]"); exitProcess(2) }
    val src = File(args[0]); val out = File(args[1]).apply { mkdirs() }
    var label = "MALICIOUS"; var source = "yerel"
    var i = 2
    while (i < args.size) {
        when (args[i]) { "--etiket" -> label = args[++i]; "--kaynak" -> source = args[++i] }
        i++
    }
    require(label in setOf("CLEAN", "RISKY", "MALICIOUS")) { "Etiket CLEAN, RISKY veya MALICIOUS olmalı" }
    val labels = sortedMapOf<String, String>()
    val sources = sortedMapOf<String, String>()
    var ok = 0; var failed = 0
    src.walkTopDown().filter { it.isFile }.forEach { f ->
        val sha = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        val facts = runCatching { ApkAnalyzer.analyze(f).facts }.getOrElse {
            System.err.println("atlandı ${sha.take(12)}: ${it.message}"); failed++; return@forEach
        }
        File(out, "$sha.facts.json").writeText(FactsJson.encode(facts))
        labels[sha] = label; sources[sha] = source; ok++
    }
    fun json(m: Map<String, String>) = m.entries.joinToString(",\n", "{\n", "\n}\n") { "  \"${it.key}\": \"${it.value}\"" }
    File(out, "etiketler.json").writeText(json(labels))
    File(out, "kaynaklar.json").writeText(json(sources))
    println("Fikstür: $ok, atlanan: $failed → ${out.path}")
}
