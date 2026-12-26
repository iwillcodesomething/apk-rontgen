package com.apkrontgen.rules.arac

import com.apkrontgen.rules.Fixtures
import java.io.File
import kotlin.test.Test

/** Geliştirme aracı (V30): her kuralın temiz ve zararlı geliştirme kümelerinde görülme sıklığı. Yalnızca çıktı üretir. */
class KuralSiklikTest {
    private fun ids(dir: String, certainOnly: Boolean = false) =
        File(Fixtures.dir, dir).listFiles { f -> f.name.endsWith(".facts.json") }.orEmpty().associate { f ->
            val fs = Fixtures.ruleSet.engine.evaluate(Fixtures.load("$dir/${f.name}"))
            f.name.removeSuffix(".facts.json") to fs.filter { !certainOnly || !it.uncertainOrigin }.map { it.ruleId }.toSet()
        }

    @Test
    fun siklik() {
        if (System.getProperty("siklik") == null) return
        val clean = ids("olcum-sdk") .filterKeys { it !in setOf("ebeveyn-denetimi", "uygulama-magazasi") } + ids("ayrik/temiz-aosp") + ids("ayrik/temiz-google")
        val mal = ids("kalip") + ids("kalip2")
        val cleanC = ids("olcum-sdk", true).filterKeys { it !in setOf("ebeveyn-denetimi", "uygulama-magazasi") } + ids("ayrik/temiz-aosp", true) + ids("ayrik/temiz-google", true)
        val all = (clean.values + mal.values).flatten().toSet().sorted()
        val out = StringBuilder("kural\ttemiz(${clean.size})\ttemiz-kesin\tzararlı(${mal.size})\n")
        all.forEach { r -> out.append("$r\t${clean.values.count { r in it }}\t${cleanC.values.count { r in it }}\t${mal.values.count { r in it }}\n") }
        // V31: -Dkurallar=A,B verilirse bu kuralları tetikleyen örneklerin adları da yazılır (k3 dahil).
        System.getProperty("kurallar")?.split(',')?.filter { it.isNotBlank() }?.let { want ->
            val c3 = clean + ids("ayrik/temiz-k3")
            val m3 = mal + ids("sentetik").filterKeys { it == "tehlikeli" }
            want.forEach { r ->
                out.append("\n$r\ttemiz: ${c3.filterValues { r in it }.keys.sorted()}\tzararlı: ${m3.filterValues { r in it }.keys.sorted()}")
            }
        }
        File(System.getProperty("siklik")).writeText(out.toString())
    }
}
