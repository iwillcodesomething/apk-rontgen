package com.apkrontgen.rules

import com.apkrontgen.core.i18n.t

/**
 * V9: paylaşılabilir rapor içeriği (metin ve PDF aynı bloklardan üretilir).
 * Kanıtlar, uyarılar ve statik analizin sınırları eksiksiz yer alır.
 */
object ReportText {
    sealed interface Block {
        data class Title(val text: String) : Block
        data class Heading(val text: String) : Block
        data class Paragraph(val text: String) : Block
        data class Bullet(val text: String, val level: Int = 0) : Block
    }

    fun blocks(report: Report, generatedAt: String, appVersion: String, diff: VersionDiff? = null): List<Block> = buildList {
        val f = report.facts
        val m = f.manifest
        add(Block.Title(t("APK Röntgen raporu", "APK Röntgen report") + ": " + (m.label ?: m.packageName)))
        add(Block.Paragraph(listOfNotNull(
            m.packageName,
            m.versionName?.let { t("sürüm $it", "version $it") },
            f.source.fileName,
        ).joinToString(" · ")))
        add(Block.Paragraph("SHA-256: ${f.source.sha256}"))
        add(Block.Paragraph(t("Oluşturuldu: $generatedAt · APK Röntgen $appVersion · kurallar ${report.rulesVersion}",
            "Generated: $generatedAt · APK Röntgen $appVersion · rules ${report.rulesVersion}")))

        add(Block.Heading(t("Risk puanı: ${report.score}/100 (${report.level.label})", "Risk score: ${report.score}/100 (${report.level.label})")))
        report.verdict?.let { v ->
            add(Block.Paragraph(v.headline))
            add(Block.Paragraph(v.summary))
            v.steps.forEach { add(Block.Bullet(it)) }
        }
        report.floorReason?.let { add(Block.Paragraph(t("Alt sınır: $it", "Minimum score applied: $it"))) }
        if (report.patterns.isNotEmpty()) {
            val titles = report.findings.associate { it.ruleId to it.title }
            add(Block.Heading(t("Zararlı davranış kalıpları (${report.patterns.size})", "Malicious behaviour patterns (${report.patterns.size})")))
            report.patterns.forEach { p ->
                add(Block.Bullet("${p.title} (${p.id})"))
                add(Block.Bullet(p.description, 1))
                p.ruleIds.forEach { id -> add(Block.Bullet(t("Dayanak: ", "Based on: ") + (titles[id] ?: id) + " ($id)", 2)) }
            }
        }
        report.installSourceNote?.let { add(Block.Paragraph(it)) }

        diff?.takeIf { it.hasChanges }?.let { d ->
            add(Block.Heading(t("Önceki taramaya göre", "Compared with the previous scan")))
            d.warnings.forEach { add(Block.Bullet(it)) }
        }

        fun finding(fi: Finding) {
            add(Block.Bullet((if (fi.informational) "" else "[${fi.severity.label}] ") + "${fi.title} (${fi.ruleId})"))
            add(Block.Bullet(fi.description, 1))
            add(Block.Bullet(t("Ne yapmalı: ", "What to do: ") + fi.advice, 1))
            fi.evidence.forEach { e -> add(Block.Bullet(t("Kanıt: ", "Evidence: ") + e.value + (e.detail?.let { " ($it)" } ?: ""), 2)) }
        }
        val ind = report.indicators
        add(Block.Heading(t("Zararlı yazılım belirtileri (${ind.size})", "Signs of malware (${ind.size})")))
        if (ind.isEmpty()) add(Block.Paragraph(t("Bu sürümün kurallarıyla zararlı yazılım belirtisi bulunmadı.", "No signs of malware with this version's rules.")))
        ind.forEach { finding(it) }
        val notes = report.privacyNotes
        if (notes.isNotEmpty()) {
            add(Block.Heading(t("Gizlilik notları (${notes.size})", "Privacy notes (${notes.size})")))
            add(Block.Paragraph(t("Normal uygulamalarda da sık görülür; tek başına zararlı olduğunu göstermez ve puanı az etkiler.",
                "Common in normal apps too; on their own they don't indicate malware and affect the score only a little.")))
            notes.forEach { finding(it) }
        }

        if (report.trackers.isNotEmpty()) {
            add(Block.Heading(t("Takipçiler (${report.trackers.size})", "Trackers (${report.trackers.size})")))
            report.trackers.forEach { tr ->
                add(Block.Bullet("${tr.name} — ${TrackerCategories.labels[tr.category] ?: tr.category}: ${tr.matches.joinToString()}"))
            }
        }

        add(Block.Heading(t("İmza", "Signature")))
        add(Block.Paragraph(
            if (f.signing.verified) t("Doğrulandı, şemalar: ", "Verified, schemes: ") + f.signing.schemes.joinToString()
            else t("Doğrulanamadı", "Could not be verified"),
        ))
        f.signing.certificates.forEach { c -> add(Block.Bullet("${c.subject} · SHA-256 ${c.sha256}")) }

        add(Block.Heading(t("İstenen izinler (${m.usesPermissions.size})", "Requested permissions (${m.usesPermissions.size})")))
        m.usesPermissions.forEach { add(Block.Bullet(it.name)) }

        if (f.extractionWarnings.isNotEmpty()) {
            add(Block.Heading(t("Okunamayan kısımlar", "Parts that could not be read")))
            f.extractionWarnings.forEach { add(Block.Bullet(it)) }
        }

        add(Block.Heading(t("Bu raporun sınırları", "Limits of this report")))
        report.limitations.forEach { add(Block.Bullet(it)) }
        add(Block.Paragraph(t(
            "Bu rapor telefonda, internet bağlantısı olmadan hazırlandı. Hiçbir zaman \"kesin güvenli\" demez; risk seviyesini ve gerekçesini gösterir.",
            "This report was produced on the phone without an internet connection. It never says \"definitely safe\"; it shows the risk level and the reasons.",
        )))
    }

    fun plain(report: Report, generatedAt: String, appVersion: String, diff: VersionDiff? = null): String = buildString {
        blocks(report, generatedAt, appVersion, diff).forEach { b ->
            when (b) {
                is Block.Title -> append(b.text).append('\n').append("=".repeat(b.text.length.coerceAtMost(60))).append("\n")
                is Block.Heading -> append('\n').append(b.text).append('\n').append("-".repeat(b.text.length.coerceAtMost(60))).append('\n')
                is Block.Paragraph -> append(b.text).append('\n')
                is Block.Bullet -> append("  ".repeat(b.level)).append("• ").append(b.text).append('\n')
            }
        }
    }
}
