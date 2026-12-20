package com.apkrontgen.rules

import com.apkrontgen.core.model.ApkFacts
import kotlinx.serialization.Serializable
import com.apkrontgen.core.i18n.t
import com.apkrontgen.core.i18n.Tr

/** Takipçi imza listesi (rules/data/rules/trackers altındaki JSON). Çevrimdışı; yalnızca uygulama güncellemesiyle değişir. */
@Serializable
data class TrackerListFile(
    val schemaVersion: Int,
    val listVersion: String,
    val source: String,
    val excludePackages: List<String> = emptyList(),
    val trackers: List<TrackerSignature>,
)

@Serializable
data class TrackerSignature(
    val id: String,
    val name: String,
    /** analytics, crash, attribution, ads, location */
    val category: String,
    val packages: List<String>,
    val hosts: List<String> = emptyList(),
)

@Serializable
data class DetectedTracker(
    val id: String,
    val name: String,
    val category: String,
    /** Eşleşen paketler ve/veya adresler. */
    val matches: List<String>,
)

object TrackerCategories {
    val labels: Map<String, String>
        get() = mapOf(
            "analytics" to t("Analitik / kullanım takibi", "Analytics / usage tracking"),
            "crash" to t("Hata raporlama", "Crash reporting"),
            "attribution" to t("Kurulum ve reklam ölçümü", "Install and ad attribution"),
            "ads" to t("Reklam", "Ads"),
            "location" to t("Konum verisi toplama", "Location data collection"),
        )
}

class TrackerDetector(private val list: TrackerListFile?) {
    fun detect(f: ApkFacts): List<DetectedTracker> {
        val list = list ?: return emptyList()
        val packages = f.code?.packages.orEmpty().keys.filter { p ->
            list.excludePackages.none { ex -> p == ex || p.startsWith("$ex.") }
        }
        val hosts = f.code?.urls.orEmpty().mapNotNull { u -> hostOf(u.value)?.let { it to u.value } }
        return list.trackers.mapNotNull { t ->
            val pk = packages.filter { p -> t.packages.any { pre -> p == pre || p.startsWith("$pre.") } }
            val hs = hosts.filter { (h, _) -> t.hosts.any { th -> h == th || h.endsWith(".$th") } }.map { it.second }
            val matches = (pk.sorted().take(3).map { Tr.t("paket: $it", "package: $it") } + hs.take(3).map { Tr.t("adres: $it", "address: $it") })
            if (matches.isEmpty()) null else DetectedTracker(t.id, t.name, t.category, matches)
        }
    }

    companion object {
        fun hostOf(url: String): String? =
            url.substringAfter("://", url).substringBefore('/').substringBefore('?').substringBefore(':').lowercase().ifBlank { null }
    }
}
