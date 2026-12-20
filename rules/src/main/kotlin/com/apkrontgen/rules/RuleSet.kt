package com.apkrontgen.rules

import kotlinx.serialization.Serializable
import com.apkrontgen.core.i18n.t

/** Alan adı listesi (rules/data/domains altındaki JSON). Her girdinin kaynağı belirtilir. */
@Serializable
data class DomainListFile(
    val id: String,
    val title: String,
    val source: String,
    val domains: List<DomainEntry>,
)

@Serializable
data class DomainEntry(val domain: String, val note: String? = null)

/** index.json'daki tüm kural dosyalarını ve alan adı listelerini yükler. */
class RuleSet(
    val version: String,
    val rules: List<Rule>,
    val domainLists: Map<String, DomainListFile> = emptyMap(),
    val trackerList: TrackerListFile? = null,
    val scoreModel: ScoreModel? = null,
) {
    val engine: RuleEngine by lazy { RuleEngine(rules, domainLists, trackerList) }

    companion object {
        fun load(source: RuleSource): RuleSet {
            val index = RuleJson.parseIndex(source.open("index.json"))
            val rules = index.files.flatMap { name ->
                RuleJson.json.decodeFromString(RuleFile.serializer(), source.open(name)).rules
            }
            val dup = rules.groupBy { it.id }.filterValues { it.size > 1 }.keys
            require(dup.isEmpty()) { t("Yinelenen kural kimliği: $dup", "Duplicate rule id: $dup") }
            val lists = index.domainLists.associate { name ->
                val l = RuleJson.json.decodeFromString(DomainListFile.serializer(), source.open(name))
                l.id to l
            }
            val trackers = index.trackers?.let { RuleJson.json.decodeFromString(TrackerListFile.serializer(), source.open(it)) }
            val model = index.scoreModel?.let { ScoreModel(RuleJson.json.decodeFromString(ScoreModelFile.serializer(), source.open(it))) }
            return RuleSet(index.rulesVersion, rules, lists, trackers, model)
        }
    }
}
