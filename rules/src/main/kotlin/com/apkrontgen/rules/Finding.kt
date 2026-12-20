package com.apkrontgen.rules

import kotlinx.serialization.Serializable

@Serializable
enum class Severity(val label: String) {
    INFO("Bilgi"), LOW("Düşük"), MEDIUM("Orta"), HIGH("Yüksek"), CRITICAL("Çok yüksek");

    companion object {
        /** V1 geçici eşleme; V4'te puan modeliyle birlikte gözden geçirilecek (KARARLAR.md). */
        fun fromWeight(w: Int): Severity = when {
            w >= 40 -> CRITICAL
            w >= 25 -> HIGH
            w >= 12 -> MEDIUM
            w >= 4 -> LOW
            else -> INFO
        }
    }
}

/** Bulgunun kanıtı: hangi izin / bayrak / sertifika / bileşen / adres. */
@Serializable
data class Evidence(
    val type: EvidenceType,
    val value: String,
    val detail: String? = null,
)

@Serializable
data class Finding(
    val ruleId: String,
    val title: String,
    val description: String,
    val advice: String,
    val weight: Int,
    val severity: Severity,
    val category: Category,
    val evidence: List<Evidence>,
)
