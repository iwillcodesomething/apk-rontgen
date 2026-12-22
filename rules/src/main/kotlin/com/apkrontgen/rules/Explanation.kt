package com.apkrontgen.rules

import com.apkrontgen.core.i18n.t

/**
 * V19: açıklanabilir rapor. Raporun başında tek bir zincir:
 * karar → neden (kalıp / birleşim / en ağır belirtiler) → bulgu → kanıt (nereden geldiği, neden önemli).
 * Ekran ve paylaşılan metin/PDF aynı zinciri kullanır. Güvenlik garantisi verilmez (değişmez kural 3).
 */
data class Explanation(
    /** Tek cümlelik karar: seviye, puan ve ana gerekçe. */
    val verdictLine: String,
    /** Zincirin hangi türden gerekçeye dayandığı. */
    val basis: Basis,
    val reasons: List<Reason>,
    /** Zincirin altına her zaman eklenen sınır cümlesi. */
    val caveat: String,
) {
    enum class Basis { PATTERN, COMBINATION, INDICATORS, NONE }

    data class Reason(
        val kind: Basis,
        val id: String,
        val title: String,
        val why: String,
        val points: Int,
        val steps: List<Step>,
    )

    data class Step(
        val ruleId: String,
        val title: String,
        /** Neden önemli: bulgunun açıklaması. */
        val why: String,
        val evidence: List<Proof>,
    )

    data class Proof(
        /** Kanıtın kaynağı: manifest izni, sınıf/yöntem, metin, adres, sertifika, bileşen… */
        val source: String,
        val value: String,
        val detail: String?,
    )
}

object Explainer {
    /** Bir gerekçe altında gösterilecek en çok kanıt (ayrıntı tam listede). */
    const val MAX_PROOFS = 4
    /** Kalıp/birleşim yoksa zincire alınan en ağır belirti sayısı. */
    const val MAX_INDICATORS = 3

    fun sourceLabel(type: EvidenceType): String = when (type) {
        EvidenceType.PERMISSION -> t("Manifest izni", "Manifest permission")
        EvidenceType.MANIFEST -> t("Manifest ayarı", "Manifest setting")
        EvidenceType.SIGNATURE -> t("İmza sertifikası", "Signing certificate")
        EvidenceType.COMPONENT -> t("Bileşen", "Component")
        EvidenceType.NETWORK_CONFIG -> t("Ağ güvenliği ayarı", "Network security config")
        EvidenceType.API -> t("Koddaki sınıf/yöntem", "Class/method in code")
        EvidenceType.STRING -> t("Koddaki metin", "String in code")
        EvidenceType.URL -> t("Adres", "Address")
        EvidenceType.TRACKER -> t("Takipçi bileşeni", "Tracker component")
    }

    fun explain(report: Report): Explanation {
        val byId = report.findings.associateBy { it.ruleId }
        fun step(id: String): Explanation.Step? = byId[id]?.let { f ->
            Explanation.Step(f.ruleId, f.title, f.description,
                f.evidence.take(MAX_PROOFS).map { Explanation.Proof(sourceLabel(it.type), it.value, it.detail) } +
                    (if (f.evidence.size > MAX_PROOFS) listOf(Explanation.Proof(t("Diğer", "More"),
                        t("+${f.evidence.size - MAX_PROOFS} kanıt daha (tam liste aşağıda)", "+${f.evidence.size - MAX_PROOFS} more (full list below)"), null)) else emptyList()))
        }
        val reasons: List<Explanation.Reason>
        val basis: Explanation.Basis
        when {
            report.patterns.isNotEmpty() -> {
                basis = Explanation.Basis.PATTERN
                reasons = report.patterns.map { p ->
                    Explanation.Reason(basis, p.id, p.title, p.description, p.points.toInt(), p.ruleIds.mapNotNull(::step))
                }
            }
            report.combos.isNotEmpty() -> {
                basis = Explanation.Basis.COMBINATION
                reasons = report.combos.map { c ->
                    Explanation.Reason(basis, c.id, c.title, c.description, c.points.toInt(), c.ruleIds.mapNotNull(::step))
                }
            }
            report.indicators.isNotEmpty() -> {
                basis = Explanation.Basis.INDICATORS
                val pts = report.contributions.associate { it.ruleId to it.points.toInt() }
                reasons = report.indicators.take(MAX_INDICATORS).map { f ->
                    Explanation.Reason(basis, f.ruleId, f.title, f.description, pts[f.ruleId] ?: f.weight, listOfNotNull(step(f.ruleId)))
                }
            }
            else -> { basis = Explanation.Basis.NONE; reasons = emptyList() }
        }
        val lvl = "${report.level.label} (${report.score}/100)"
        val main = reasons.firstOrNull()?.title
        val verdictLine = when (basis) {
            Explanation.Basis.PATTERN -> t("Risk $lvl: bilinen bir zararlı davranış kalıbına uyuyor ($main).",
                "Risk $lvl: matches a known malicious behaviour pattern ($main).")
            Explanation.Basis.COMBINATION -> t("Risk $lvl: birlikte daha tehlikeli olan belirtiler var ($main).",
                "Risk $lvl: signs that are more dangerous together ($main).")
            Explanation.Basis.INDICATORS -> t("Risk $lvl: en ağır belirti \"$main\".", "Risk $lvl: the strongest sign is \"$main\".")
            Explanation.Basis.NONE -> t("Risk $lvl: bu sürümün kurallarıyla zararlı yazılım belirtisi bulunmadı.",
                "Risk $lvl: no signs of malware with this version's rules.")
        }
        val caveat = if (basis == Explanation.Basis.NONE)
            t("Belirti bulunmaması zararsız olduğunu kanıtlamaz; sonradan indirilen veya gizlenmiş kod görülemez.",
                "No signs doesn't prove it is harmless; code downloaded later or hidden code can't be seen.")
        else t("Her gerekçenin altındaki kanıtlar dosyanın içinden okundu; kalıp eşleşmesi kesin hüküm değil, güçlü bir işarettir.",
            "The evidence under each reason was read from inside the file; a pattern match is a strong sign, not a final ruling.")
        return Explanation(verdictLine, basis, reasons, caveat)
    }
}
