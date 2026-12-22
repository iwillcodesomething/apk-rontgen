package com.apkrontgen.rules.tools

import com.apkrontgen.rules.ClasspathRuleSource
import com.apkrontgen.rules.RulePack
import java.io.File
import java.time.Instant
import kotlin.system.exitProcess

/**
 * V18: kural paketi üretir. ./gradlew :rules:pack --args="<çıktı.arpack> <paket-sürümü> <özel-anahtar.pem>"
 * Özel anahtar: CI'da GitHub sırrından geçici dosya; yoksa repodaki test anahtarı (signing/kural-paketi-test.pem).
 */
fun main(args: Array<String>) {
    if (args.size < 3) { System.err.println("Kullanım: pack <çıktı.arpack> <paket-sürümü> <özel-anahtar.pem>"); exitProcess(2) }
    val key = RulePack.privateKey(File(args[2]).readText())
    val out = File(args[0])
    out.writeText(RulePack.build(ClasspathRuleSource, args[1].toInt(), Instant.now().toString(), key))
    println("Kural paketi: ${out.path}")
}
