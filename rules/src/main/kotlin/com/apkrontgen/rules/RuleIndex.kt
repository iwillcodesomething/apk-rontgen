package com.apkrontgen.rules

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.apkrontgen.core.i18n.t

/** assets/rules/index.json: hangi kural dosyalarının hangi sürümle yükleneceği. */
@Serializable
data class RuleIndex(
    val schemaVersion: Int,
    val rulesVersion: String,
    val files: List<String>,
    val domainLists: List<String> = emptyList(),
    val trackers: String? = null,
    val scoreModel: String? = null,
    /** V12: bilinen kütüphane paketleri (uygulamanın kendi davranışı sayılmayan kod). */
    val libraries: String? = null,
)

/** Kural dosyalarını adla açan kaynak. JVM'de sınıf yolu, Android'de AssetManager. */
fun interface RuleSource {
    fun open(name: String): String
}

object RuleJson {
    val json = Json {
        ignoreUnknownKeys = false
        classDiscriminator = "type"
    }

    fun parseIndex(text: String): RuleIndex = json.decodeFromString(RuleIndex.serializer(), text)
}

/** JVM testleri ve araçlar için: sınıf yolundaki rules/ klasöründen okur. */
object ClasspathRuleSource : RuleSource {
    override fun open(name: String): String {
        val stream = ClasspathRuleSource::class.java.classLoader.getResourceAsStream("rules/$name")
            ?: error(t("Kural dosyası bulunamadı: rules/$name", "Rule file not found: rules/$name"))
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
