package com.apkrontgen.core.tools

import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.core.model.FactsJson
import java.io.File
import kotlin.system.exitProcess

/**
 * Gerçek bir APK'den zararsız fikstür üretir:
 *  - <ad>.facts.json : ApkFacts (izinler, bileşenler, imza bilgisi, dosya listesi özeti)
 *  - <ad>.manifest.xml : okunabilir manifest
 * İkili APK ASLA repoya konmaz; yalnızca bu çıktılar.
 */
fun main(args: Array<String>) {
    if (args.size < 2) {
        System.err.println("Kullanım: extractFixture <apk> <çıktı-klasörü> [ad]")
        exitProcess(2)
    }
    val apk = File(args[0])
    val outDir = File(args[1]).apply { mkdirs() }
    val name = args.getOrNull(2) ?: apk.nameWithoutExtension
    val result = ApkAnalyzer.analyze(apk)
    // Dosya adı kişisel/yerel bilgi taşıyabilir; fikstürde yalnızca verilen ad tutulur.
    val facts = result.facts.copy(source = result.facts.source.copy(fileName = "$name.apk"))
    File(outDir, "$name.facts.json").writeText(FactsJson.encode(facts) + "\n")
    result.manifestXml?.let { File(outDir, "$name.manifest.xml").writeText(it.toXmlString()) }
    println("Fikstür yazıldı: ${outDir.path}/$name.facts.json")
}
