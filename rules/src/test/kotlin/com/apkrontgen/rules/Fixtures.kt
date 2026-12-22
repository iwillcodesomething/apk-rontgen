package com.apkrontgen.rules

import com.apkrontgen.core.model.ApkFacts
import com.apkrontgen.core.model.FactsJson
import java.io.File

object Fixtures {
    val dir: File get() = File(System.getProperty("fixtures.dir") ?: "../fixtures")
    fun file(path: String) = File(dir, path)
    fun load(path: String): ApkFacts = FactsJson.decode(file(path).readText())
    val ruleSet: RuleSet by lazy { RuleSet.load(ClasspathRuleSource) }
    fun findingIds(facts: ApkFacts): Set<String> = ruleSet.engine.evaluate(facts).map { it.ruleId }.toSet()
}
