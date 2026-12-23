package com.apkrontgen.rules

import kotlinx.serialization.Serializable
import java.net.URI
import com.apkrontgen.core.i18n.t

/**
 * V8: bir taramanın cihazda saklanan özeti. Yalnızca karşılaştırma için gereken alanlar tutulur;
 * APK'nin kendisi veya dosya içeriği saklanmaz. Hiçbir şey cihaz dışına gönderilmez.
 */
@Serializable
data class ScanSummary(
    val packageName: String,
    val label: String? = null,
    val versionCode: Long? = null,
    val versionName: String? = null,
    val sha256: String,
    val fileName: String? = null,
    /** Tarama zamanı (epoch ms). */
    val scannedAt: Long,
    val score: Int,
    val level: RiskLevel,
    val rulesVersion: String,
    val certificates: List<String> = emptyList(),
    val signatureVerified: Boolean = false,
    val permissions: List<String> = emptyList(),
    val trackers: List<String> = emptyList(),
    val hosts: List<String> = emptyList(),
    /** Bulgu kimliği → başlık. */
    val findings: Map<String, String> = emptyMap(),
    /** Kurulu uygulamadan mı tarandı (güncelleme takibi için). */
    val fromInstalled: Boolean = false,
    /** Kurulu uygulamanın son güncellenme zamanı (epoch ms), varsa. */
    val installedUpdateTime: Long? = null,
    /** V22: kaynağı karartılmış kütüphane kodu olabilen (yarım ağırlıklı) bulgular. */
    val uncertain: List<String> = emptyList(),
) {
    companion object {
        const val SCHEMA = 1

        fun of(report: Report, scannedAt: Long, fromInstalled: Boolean = false, installedUpdateTime: Long? = null): ScanSummary {
            val f = report.facts
            val m = f.manifest
            return ScanSummary(
                packageName = m.packageName,
                label = m.label,
                versionCode = m.versionCode,
                versionName = m.versionName,
                sha256 = f.source.sha256,
                fileName = f.source.fileName,
                scannedAt = scannedAt,
                score = report.score,
                level = report.level,
                rulesVersion = report.rulesVersion,
                certificates = f.signing.certificates.map { it.sha256 },
                signatureVerified = f.signing.verified,
                permissions = m.usesPermissions.map { it.name }.distinct().sorted(),
                trackers = report.trackers.map { it.name }.distinct().sorted(),
                hosts = f.code?.urls.orEmpty().mapNotNull { hostOf(it.value) }.distinct().sorted(),
                findings = report.findings.associate { it.ruleId to it.title },
                fromInstalled = fromInstalled,
                installedUpdateTime = installedUpdateTime,
                uncertain = report.findings.filter { it.uncertainOrigin }.map { it.ruleId },
            )
        }

        /** "http://a.b:81/x" → "a.b:81"; çıplak "1.2.3.4:5" olduğu gibi. */
        fun hostOf(url: String): String? = runCatching {
            if ("://" !in url) return url.substringBefore('/').takeIf { it.isNotBlank() }
            val u = URI(url.trim())
            val h = u.host ?: return null
            if (u.port > 0) "$h:${u.port}" else h
        }.getOrNull()
    }
}

/** İki tarama arasındaki fark (eski → yeni). */
data class VersionDiff(
    val old: ScanSummary,
    val new: ScanSummary,
    /** Önem sırasıyla uyarılar; imza değişimi her zaman ilk sıradadır. */
    val warnings: List<String>,
    val addedPermissions: List<String>,
    val removedPermissions: List<String>,
    val addedTrackers: List<String>,
    val removedTrackers: List<String>,
    val addedHosts: List<String>,
    val removedHosts: List<String>,
    /** Kimlik → başlık. */
    val addedFindings: Map<String, String>,
    val removedFindings: Map<String, String>,
    val signatureChanged: Boolean,
    val downgrade: Boolean,
) {
    val scoreDelta: Int get() = new.score - old.score
    /** Kurallar iki tarama arasında güncellendiyse bazı bulgu farkları kural değişikliğinden olabilir. */
    val rulesChanged: Boolean get() = old.rulesVersion != new.rulesVersion
    val sameFile: Boolean get() = old.sha256 == new.sha256
    val hasChanges: Boolean get() = signatureChanged || downgrade || addedPermissions.isNotEmpty() || removedPermissions.isNotEmpty() ||
        addedTrackers.isNotEmpty() || removedTrackers.isNotEmpty() || addedHosts.isNotEmpty() || removedHosts.isNotEmpty() ||
        addedFindings.isNotEmpty() || removedFindings.isNotEmpty()

    companion object {
        fun compare(old: ScanSummary, new: ScanSummary): VersionDiff {
            require(old.packageName == new.packageName) { t("Farklı paketler karşılaştırılamaz", "Different packages can't be compared") }
            fun added(a: List<String>, b: List<String>) = (b.toSet() - a.toSet()).sorted()
            val sigChanged = old.certificates.isNotEmpty() && new.certificates.isNotEmpty() &&
                old.certificates.toSet().intersect(new.certificates.toSet()).isEmpty()
            val oldV = old.versionCode
            val newV = new.versionCode
            val downgrade = oldV != null && newV != null && newV < oldV
            val addedPerms = added(old.permissions, new.permissions)
            val addedFind = new.findings.filterKeys { it !in old.findings }
            val removedFind = old.findings.filterKeys { it !in new.findings }

            val warnings = buildList {
                if (sigChanged) add(
                    t(
                        "İmzalayan değişti: bu sürüm önceki sürümü imzalayan geliştiriciden gelmiyor olabilir. " +
                            "Resmi bir anahtar değişikliği duyurusu yoksa bunu sahte veya değiştirilmiş sürüm işareti sayın.",
                        "Signer changed: this version may not come from the developer who signed the previous version. " +
                            "Unless there is an official key change announcement, treat this as a sign of a fake or modified version.",
                    ),
                )
                if (!new.signatureVerified && old.signatureVerified) add(t("Yeni sürümün imzası doğrulanamadı; önceki sürümünki doğrulanmıştı.", "The new version's signature couldn't be verified; the previous version's was verified."))
                if (downgrade) add(t("Sürüm numarası düşmüş (${oldV} → ${newV}): eski sürüme geri dönüş, bilinen açıkları geri getirebilir.", "Version number went down (${oldV} → ${newV}): going back to an older version can bring back known security holes."))
                if (addedPerms.isNotEmpty()) add(t("Yeni izin istiyor: ", "Asks for new permissions: ") + addedPerms.joinToString { it.substringAfterLast('.') })
                val newTrackers = added(old.trackers, new.trackers)
                if (newTrackers.isNotEmpty()) add(t("Yeni takipçi eklenmiş: ", "New trackers added: ") + newTrackers.joinToString())
                val newHosts = added(old.hosts, new.hosts)
                if (newHosts.isNotEmpty()) add(t("Yeni sunucu adresleri: ", "New server addresses: ") + newHosts.take(8).joinToString() + if (newHosts.size > 8) " (+${newHosts.size - 8})" else "")
                if (new.score - old.score >= 10) add(t("Risk puanı arttı: ${old.score} → ${new.score}.", "Risk score went up: ${old.score} → ${new.score}."))
            }
            return VersionDiff(
                old, new, warnings,
                addedPermissions = addedPerms,
                removedPermissions = added(new.permissions, old.permissions),
                addedTrackers = added(old.trackers, new.trackers),
                removedTrackers = added(new.trackers, old.trackers),
                addedHosts = added(old.hosts, new.hosts),
                removedHosts = added(new.hosts, old.hosts),
                addedFindings = addedFind,
                removedFindings = removedFind,
                signatureChanged = sigChanged,
                downgrade = downgrade,
            )
        }
    }
}
