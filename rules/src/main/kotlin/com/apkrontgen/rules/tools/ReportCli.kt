package com.apkrontgen.rules.tools

import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.core.model.FactsJson
import com.apkrontgen.rules.ClasspathRuleSource
import com.apkrontgen.rules.ReportBuilder
import com.apkrontgen.rules.RuleSet
import com.apkrontgen.rules.ReportText
import java.io.File
import kotlin.system.exitProcess

/** Geliştirici aracı: bir APK'yi veya fikstür JSON'unu raporlar. ./gradlew :rules:report --args="<apk|facts.json> [--metin]" */
fun main(args: Array<String>) {
    val f = File(args.firstOrNull() ?: run { System.err.println("Kullanım: report <apk|facts.json>"); exitProcess(2) })
    val facts = if (f.name.endsWith(".json")) FactsJson.decode(f.readText()) else ApkAnalyzer.analyze(f).facts
    val report = ReportBuilder.build(facts, RuleSet.load(ClasspathRuleSource))
    if ("--metin" in args) { print(ReportText.plain(report, "-", "cli")); return }
    println("${facts.manifest.label ?: "?"} (${facts.manifest.packageName}) — puan ${report.score}/100, ${report.level.label}")
    facts.extractionWarnings.forEach { println("  ! $it") }
    report.verdict?.let { v -> println("Öneri: ${v.headline}"); v.steps.forEach { println("  * $it") } }
    report.floorReason?.let { println("Taban kuralı: $it") }
    report.combos.forEach { println("Birleşim +${it.points}: ${it.title} ${it.ruleIds}") }
    report.patterns.forEach { println("Kalıp: ${it.id} ${it.ruleIds}") }
    println("Katkılar: " + report.contributions.take(6).joinToString { "${it.ruleId}=${"%.1f".format(it.points)}" })
    for (x in report.findings) {
        println("[${x.severity.label}] ${x.ruleId} (${x.weight}): ${x.title}")
        x.evidence.forEach { println("      - ${it.value}${it.detail?.let { d -> "  ($d)" } ?: ""}") }
    }
}
