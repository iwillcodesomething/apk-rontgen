package com.apkrontgen.rules

import com.apkrontgen.core.i18n.t

/**
 * V17: kurulum/güncellemede otomatik tarama kuralları (cihazdan bağımsız, test edilebilir).
 * Kuyruk: değişen paketlerden taranacakları seçer; karar metni: bildirimde gösterilecek sonuç.
 */
object AutoScanPolicy {
    /** Tek çalıştırmada en çok taranacak uygulama (pil dostu; kalanlar bir sonraki çalıştırmada). */
    const val MAX_PER_RUN = 12

    data class Candidate(
        val packageName: String,
        val installed: Boolean,
        /** Sistem uygulaması ve güncellenmemiş: taranmaz. */
        val untouchedSystem: Boolean,
        /** Aynı kural sürümüyle bu güncellemeden sonra zaten tarandı. */
        val alreadyScanned: Boolean,
    )

    /** Taranacak paketler: kendisi, kaldırılmış, dokunulmamış sistem ve zaten taranmış olanlar çıkar; tekrarlar birleşir. */
    fun queue(candidates: List<Candidate>, self: String, pending: List<String> = emptyList()): Pair<List<String>, List<String>> {
        val byName = candidates.associateBy { it.packageName }
        val wanted = (pending + candidates.map { it.packageName }).distinct().filter { p ->
            val c = byName[p]
            p != self && (c == null || (c.installed && !c.untouchedSystem && !c.alreadyScanned))
        }
        return wanted.take(MAX_PER_RUN) to wanted.drop(MAX_PER_RUN)
    }

    enum class Outcome { NO_SIGNS, SUSPICIOUS, MALICIOUS }

    fun outcome(report: Report): Outcome = when {
        report.patterns.isNotEmpty() || report.level >= RiskLevel.HIGH -> Outcome.MALICIOUS
        report.level == RiskLevel.MEDIUM -> Outcome.SUSPICIOUS
        else -> Outcome.NO_SIGNS
    }

    data class Notice(val title: String, val text: String, val outcome: Outcome)

    /** Bildirim metni. "Güvenli" denmez; zararlı belirtisi yoksa bile bunun kanıt olmadığı söylenir. */
    fun notice(report: Report, appName: String, updated: Boolean): Notice {
        val o = outcome(report)
        val what = if (updated) t("güncellendi", "updated") else t("kuruldu", "installed")
        val lvl = "${report.level.label} ${report.score}/100"
        val main = report.explanation.reasons.firstOrNull()?.title
        return when (o) {
            Outcome.MALICIOUS -> Notice(
                t("Zararlı görünüyor: $appName", "Looks malicious: $appName"),
                t("$appName $what. Risk $lvl", "$appName $what. Risk $lvl") + (main?.let { " · $it" } ?: "") +
                    t(". Raporu görmek için dokunun.", ". Tap to see the report."), o)
            Outcome.SUSPICIOUS -> Notice(
                t("Şüpheli: $appName", "Suspicious: $appName"),
                t("$appName $what. Risk $lvl", "$appName $what. Risk $lvl") + (main?.let { " · $it" } ?: "") +
                    t(". Raporu görmek için dokunun.", ". Tap to see the report."), o)
            Outcome.NO_SIGNS -> Notice(
                t("Zararlı belirtisi yok: $appName", "No signs of malware: $appName"),
                t("$appName $what. Risk $lvl. Bu, zararsız olduğunu kanıtlamaz.", "$appName $what. Risk $lvl. This doesn't prove it is harmless."), o)
        }
    }
}
