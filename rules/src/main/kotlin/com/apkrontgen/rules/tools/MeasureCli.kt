package com.apkrontgen.rules.tools

import com.apkrontgen.core.model.FactsJson
import com.apkrontgen.rules.ClasspathRuleSource
import com.apkrontgen.rules.Measurement
import com.apkrontgen.rules.ReportBuilder
import com.apkrontgen.rules.RuleJson
import com.apkrontgen.rules.RuleSet
import com.apkrontgen.rules.ScoreModel
import com.apkrontgen.rules.ScoreModelFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/**
 * V10 ölçüm aracı:
 *   ./gradlew :rules:measure --args="<klasör|dosya>... [--labels etiketler.json]... [--model aday-puan-modeli.json] [--out olcum.md]"
 * Girdiler: *.facts.json fikstürleri ve cihazdan dışa aktarılan *.jsonl dosyaları (Measurement.DeviceRecord).
 * Etiketler: dosya adı (".facts.json" olmadan) → CLEAN | RISKY | MALICIOUS.
 */
fun main(args: Array<String>) {
    val inputs = mutableListOf<File>()
    val labels = mutableListOf<File>()
    var model: File? = null
    var out: File? = null
    var i = 0
    while (i < args.size) {
        when (args[i]) {
            "--labels" -> labels += File(args[++i])
            "--model" -> model = File(args[++i])
            "--out" -> out = File(args[++i])
            else -> inputs += File(args[i])
        }
        i++
    }
    val rs = RuleSet.load(ClasspathRuleSource)
    // --labels birden çok kez verilebilir; dosyalar birleştirilir.
    val labelMap = labels.filter { it.exists() }.flatMap { f ->
        Json.parseToJsonElement(f.readText()).jsonObject.mapValues { Measurement.Expected.valueOf(it.value.jsonPrimitive.content) }.entries
    }.associate { it.key to it.value }

    val samples = mutableListOf<Measurement.Sample>()
    inputs.flatMap { if (it.isDirectory) it.walkTopDown().filter { f -> f.isFile }.toList() else listOf(it) }.sorted().forEach { f ->
        when {
            f.name.endsWith(".facts.json") -> {
                val name = f.name.removeSuffix(".facts.json")
                val report = ReportBuilder.build(FactsJson.decode(f.readText()), rs)
                samples += Measurement.Sample(name, labelMap[name] ?: Measurement.Expected.UNKNOWN, report.findings.map { it.ruleId }.toSet(), "fikstür", report.findings.filter { it.uncertainOrigin }.map { it.ruleId }.toSet())
            }
            f.name.endsWith(".jsonl") -> f.readLines().filter { it.isNotBlank() }.forEach { line ->
                val r = RuleJson.json.decodeFromString(Measurement.DeviceRecord.serializer(), line)
                val name = r.summary.label ?: r.summary.packageName
                samples += Measurement.Sample(name, labelMap[r.summary.packageName] ?: Measurement.expectedOf(r), r.summary.findings.keys, "cihaz", r.summary.uncertain.toSet())
            }
        }
    }
    val current = Measurement.measure(samples, rs)
    val md = StringBuilder(Measurement.markdown(current, "Mevcut model (${rs.scoreModel?.version}, kurallar ${rs.version})"))
    model?.let { mf ->
        val alt = ScoreModel(RuleJson.json.decodeFromString(ScoreModelFile.serializer(), mf.readText()))
        md.append("\n").append(Measurement.markdown(Measurement.measure(samples, rs, alt), "Aday model (${alt.version})"))
    }
    out?.writeText(md.toString()) ?: println(md)
    println("Örnek: ${samples.size}; temiz yüksek+ %${current.cleanHighRate * 100}; zararlı orta altı %${current.maliciousBelowMediumRate * 100}")
}
