package com.apkrontgen.rules

/** index.json'daki tüm kural dosyalarını yükler. */
class RuleSet(val version: String, val rules: List<Rule>) {
    val engine: RuleEngine by lazy { RuleEngine(rules) }

    companion object {
        fun load(source: RuleSource): RuleSet {
            val index = RuleJson.parseIndex(source.open("index.json"))
            val rules = index.files.flatMap { name ->
                RuleJson.json.decodeFromString(RuleFile.serializer(), source.open(name)).rules
            }
            val dup = rules.groupBy { it.id }.filterValues { it.size > 1 }.keys
            require(dup.isEmpty()) { "Yinelenen kural kimliği: $dup" }
            return RuleSet(index.rulesVersion, rules)
        }
    }
}
