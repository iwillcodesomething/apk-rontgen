package com.apkrontgen.app

import com.apkrontgen.core.model.FactsJson
import com.apkrontgen.rules.ClasspathRuleSource
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.ReportBuilder
import com.apkrontgen.rules.RuleSet
import java.io.File

/** Uygulama testleri için: repodaki zararsız fikstürlerden rapor. */
object TestSupport {
    val fixtures: File get() = File(System.getProperty("fixtures.dir"))
    private val rules: RuleSet by lazy { RuleSet.load(ClasspathRuleSource) }
    fun report(path: String): Report = ReportBuilder.build(FactsJson.decode(File(fixtures, path).readText()), rules)
}
