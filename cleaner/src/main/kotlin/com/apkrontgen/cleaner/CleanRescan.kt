package com.apkrontgen.cleaner

import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.core.model.ApkFacts
import com.apkrontgen.core.model.CodeRef
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.ReportBuilder
import com.apkrontgen.rules.RuleSet
import java.io.File

/**
 * Temizlenmiş kopyayı yeniden tarar. Derin temizlikte APK Röntgen'in eklediği etkisiz sarmalayıcılar
 * (ör. hiçbir kod yüklemeyen yükleyici sınıfı) bulgu sayılmaz. Bu ayıklama yalnızca APK Röntgen'in
 * kendi ürettiği kopyaya uygulanır; dışarıdan gelen bir APK'de aynı paket adı ayrıcalık sağlamaz.
 */
object CleanRescan {
    fun report(result: CleanResult, displayName: String, ruleSet: RuleSet): Report {
        val facts = ApkAnalyzer.analyze(result.output, displayName).facts
        var f = if (result.deep) withoutOwnStubs(facts) else facts
        // Kapatılan ve kodda yeniden açılması engellenen bileşenler artık çalışamaz: puana katılmaz.
        if (result.componentsLocked) f = f.copy(
            manifest = f.manifest.copy(components = f.manifest.components.filter { it.enabled != false }),
            deviceAdmins = f.deviceAdmins.filter { a -> f.manifest.components.none { it.name == a.receiver && it.enabled == false } },
        )
        return ReportBuilder.build(f, ruleSet)
    }

    private fun withoutOwnStubs(f: ApkFacts): ApkFacts {
        val code = f.code ?: return f
        val prefix = DexNeutralizer.STUB_PACKAGE + "."
        fun List<CodeRef>.clean() = mapNotNull { r ->
            val src = r.sources.filterNot { it.startsWith(prefix) }
            if (src.isEmpty() && r.sources.isNotEmpty()) null else r.copy(sources = src, sourceCount = (r.sourceCount - (r.sources.size - src.size)).coerceAtLeast(src.size))
        }
        return f.copy(
            code = code.copy(
                apiCalls = code.apiCalls.clean(),
                urls = code.urls.clean(),
                notableStrings = code.notableStrings.clean(),
                packages = code.packages.filterKeys { it != DexNeutralizer.STUB_PACKAGE },
            ),
        )
    }
}
