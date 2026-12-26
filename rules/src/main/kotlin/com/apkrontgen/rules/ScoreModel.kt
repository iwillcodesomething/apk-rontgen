package com.apkrontgen.rules

import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Risk puanı modeli (V4). Parametreler rules/data/rules/puan-modeli.json'da, gerekçeleri docs/KARARLAR.md'de.
 *
 * 1) Her kategoride bulgular ağırlığa göre sıralanır; i. bulgu ağırlığı decay^i ile çarpılarak toplanır
 *    (aynı türden çok bulgu puanı şişirmesin), toplam kategori tavanıyla sınırlanır.
 * 2) Tehlikeli birleşimler (combo) ek puan verir.
 * 3) Ham toplam T doygunluk eğrisiyle 0–100'e çevrilir: 100·(1−e^(−T/k)).
 * 4) Önem sınırı: genel seviye, en ağır bulgunun ötesine yalnızca yeterli sayıda bulgu birikirse çıkar.
 * 5) Taban kuralları (ör. imzası doğrulanamayan dosya en az 75) uygulanır.
 *
 * Model 2.0 (V12, Ekrem: "amacımız ... zararlı mı değil mi algılamak"): puanı zararlı yazılım belirtileri belirler.
 * [ScoreModelFile.informational] listesindeki bulgular (sıradan izinler, takipçiler, WebView, şifresiz bağlantı…)
 * "gizlilik notu"dur: hepsi birlikte en fazla [ScoreModelFile.informationalCap] ham puan katar, tek başına
 * Düşük'ün üstüne çıkaramaz. Önem sınırı yalnızca belirti bulgularına bakar.
 */
@Serializable
data class ScoreModelFile(
    val schemaVersion: Int,
    val modelVersion: String,
    val saturationK: Double,
    val decay: Double,
    val informationalCap: Double = 0.0,
    val informational: List<String> = emptyList(),
    val categoryCaps: Map<String, Double>,
    val floors: List<Floor> = emptyList(),
    val combos: List<Combo> = emptyList(),
    val severityCaps: List<SeverityCap> = emptyList(),
    /** V15: zararlı davranış kalıpları (banka truva atı, dropper, casus, abonelik dolandırıcılığı, cihaz yöneticisi). */
    val patterns: List<Pattern> = emptyList(),
    /**
     * V30 kanıt kapısı: hiçbir zararlı davranış kalıbı eşleşmediyse puan bu değeri aşamaz (Orta'nın üst sınırı).
     * İzinler ve yaygın kod özellikleri toplanarak "Yüksek" üretmez; "Yüksek" ve üstü birlikte görülen davranış kanıtı ister.
     * İmzası bozuk dosya gibi bütünlük alt sınırları ([floors]) kapıdan sonra uygulanır.
     */
    val evidenceGateCap: Int? = null,
    /** V30: kötü niyet işaretleri (temiz geliştirme kümelerinde neredeyse hiç görülmeyen, komuta/hedef kanıtı). Kalıplar bunlardan birini ister. */
    val intentMarkers: List<String> = emptyList(),
) {
    /** Kalıp: her grubun [Group.anyOf] listesinden en az [Group.min] bulgu bulunmalı. Eşleşince [points] eklenir ve puan en az [minScore] olur. */
    @Serializable
    data class Pattern(
        val id: String,
        val title: String,
        val description: String,
        val titleEn: String? = null,
        val descriptionEn: String? = null,
        val groups: List<Group>,
        val points: Double,
        val minScore: Int,
    ) {
        /** [certainOnly]: yalnızca kaynağı belirsiz olmayan (kütüphaneye ait olabileceği düşünülmeyen) bulgular sayılır. */
        @Serializable data class Group(val anyOf: List<String>, val min: Int = 1, val certainOnly: Boolean = false)
        val localTitle: String get() = if (com.apkrontgen.core.i18n.Tr.isEnglish) titleEn ?: title else title
        val localDescription: String get() = if (com.apkrontgen.core.i18n.Tr.isEnglish) descriptionEn ?: description else description
    }

    /** En ağır bulgu [maxSeverity] ise (ve birleşim/alt sınır yoksa) puan [capScore]'u aşamaz;
     *  [maxSeverity] veya üstü önemde en az [exceedWhenAtLeast] bulgu varsa sınır uygulanmaz. */
    @Serializable
    data class SeverityCap(val maxSeverity: Severity, val exceedWhenAtLeast: Int, val capScore: Int)

    @Serializable
    data class Floor(val anyOf: List<String> = emptyList(), val minWeight: Int? = null, val minScore: Int, val reason: String, val reasonEn: String? = null) {
        val localReason: String get() = if (com.apkrontgen.core.i18n.Tr.isEnglish) reasonEn ?: reason else reason
    }

    @Serializable
    data class Combo(
        val id: String,
        val requires: List<String>,
        val anyOf: List<String> = emptyList(),
        val points: Double,
        val title: String,
        val description: String,
        val titleEn: String? = null,
        val descriptionEn: String? = null,
    ) {
        val localTitle: String get() = if (com.apkrontgen.core.i18n.Tr.isEnglish) titleEn ?: title else title
        val localDescription: String get() = if (com.apkrontgen.core.i18n.Tr.isEnglish) descriptionEn ?: description else description
    }
}

/** Puana katkı: hangi bulgu kaç puanlık ham katkı yaptı. */
@Serializable
data class Contribution(val ruleId: String, val title: String, val points: Double)

/** V15: eşleşen zararlı davranış kalıbı ve onu oluşturan bulgular (gruplara göre). */
@Serializable
data class PatternHit(val id: String, val title: String, val description: String, val points: Double, val ruleIds: List<String>, val groups: List<List<String>> = emptyList())

@Serializable
data class ComboHit(val id: String, val title: String, val description: String, val points: Double, val ruleIds: List<String>)

data class ScoreResult(
    val score: Int,
    val raw: Double,
    val contributions: List<Contribution>,
    val combos: List<ComboHit>,
    val floorReason: String?,
    val patterns: List<PatternHit> = emptyList(),
)

class ScoreModel(private val m: ScoreModelFile) {
    val version: String get() = m.modelVersion
    private val info = m.informational.toSet()

    /** Bulgu yalnızca gizlilik notu mu (zararlı yazılım belirtisi değil). */
    fun isInformational(ruleId: String) = ruleId in info

    fun score(findings: List<Finding>): ScoreResult {
        val contributions = mutableListOf<Contribution>()
        var total = 0.0
        val (notes, indicators) = findings.partition { isInformational(it.ruleId) }
        var noteSum = 0.0
        notes.sortedByDescending { it.weight }.forEachIndexed { i, f ->
            val add = (f.weight * m.decay.pow(i)).coerceAtMost((m.informationalCap - noteSum).coerceAtLeast(0.0))
            noteSum += add
            if (add > 0) contributions += Contribution(f.ruleId, f.title, add)
        }
        total += noteSum
        for ((cat, list) in indicators.groupBy { it.category }) {
            val cap = m.categoryCaps[cat.name] ?: 30.0
            var catSum = 0.0
            list.sortedByDescending { it.weight }.forEachIndexed { i, f ->
                val raw = f.weight * m.decay.pow(i)
                val add = raw.coerceAtMost((cap - catSum).coerceAtLeast(0.0))
                catSum += add
                if (add > 0) contributions += Contribution(f.ruleId, f.title, add)
            }
            total += catSum
        }
        val ids = findings.map { it.ruleId }.toSet()
        val certainIds = findings.filterNot { it.uncertainOrigin }.map { it.ruleId }.toSet()
        val combos = m.combos.mapNotNull { c ->
            if (!ids.containsAll(c.requires)) return@mapNotNull null
            val extra = c.anyOf.filter { it in ids }
            if (c.anyOf.isNotEmpty() && extra.isEmpty()) return@mapNotNull null
            ComboHit(c.id, c.localTitle, c.localDescription, c.points, c.requires + extra)
        }
        total += combos.sumOf { it.points }
        val patterns = m.patterns.mapNotNull { p ->
            val hits = p.groups.map { g -> g.anyOf.filter { if (g.certainOnly) it in certainIds else it in ids } }
            if (p.groups.zip(hits).any { (g, h) -> h.size < g.min }) null
            else PatternHit(p.id, p.localTitle, p.localDescription, p.points, hits.flatten().distinct(), hits)
        }
        total += patterns.sumOf { it.points }

        var score = (100 * (1 - exp(-total / m.saturationK))).roundToInt().coerceIn(0, 100)
        if (combos.isEmpty() && patterns.isEmpty() && findings.isNotEmpty()) {
            // Önem sınırı yalnızca belirtilere bakar; hiç belirti yoksa en ağır sınıf "Bilgi" sayılır (Düşük sınırı).
            val maxSev = indicators.maxOfOrNull { it.severity } ?: Severity.INFO
            m.severityCaps.firstOrNull { it.maxSeverity == maxSev || (maxSev < Severity.LOW && it.maxSeverity == Severity.LOW) }?.let { cap ->
                val atLeast = indicators.count { it.severity >= cap.maxSeverity }
                if (atLeast < cap.exceedWhenAtLeast) score = score.coerceAtMost(cap.capScore)
            }
        }
        var floorReason: String? = null
        if (m.evidenceGateCap != null && patterns.isEmpty() && score > m.evidenceGateCap) {
            score = m.evidenceGateCap
            floorReason = com.apkrontgen.core.i18n.t(
                "Zararlı davranış kalıbı ve kötü niyet işareti bulunmadığı için puan Orta ile sınırlandı; izinler ve yetkiler tek başına \"Yüksek\" sayılmaz.",
                "No malicious behaviour pattern or intent marker was found, so the score is capped at Medium; permissions and capabilities alone don't count as \"High\".")
        }
        for (fl in m.floors) {
            val hit = (fl.anyOf.isNotEmpty() && fl.anyOf.any { it in ids }) ||
                (fl.minWeight != null && indicators.any { it.weight >= fl.minWeight })
            if (hit && score < fl.minScore) {
                score = fl.minScore
                floorReason = fl.localReason
            }
        }
        for (p in patterns) {
            val min = m.patterns.first { it.id == p.id }.minScore
            if (score < min) { score = min; floorReason = com.apkrontgen.core.i18n.t("Zararlı davranış kalıbı: ${p.title}", "Malicious behaviour pattern: ${p.title}") }
        }
        return ScoreResult(score, total, contributions.sortedByDescending { it.points }, combos, floorReason, patterns)
    }
}
