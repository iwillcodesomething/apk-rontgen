package com.apkrontgen.rules

import kotlinx.serialization.Serializable
import com.apkrontgen.core.i18n.t

@Serializable
enum class Severity(private val tr: String, private val en: String) {
    INFO("Bilgi", "Info"), LOW("Düşük", "Low"), MEDIUM("Orta", "Medium"), HIGH("Yüksek", "High"), CRITICAL("Çok yüksek", "Very high");

    val label: String get() = t(tr, en)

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
    /** V22: kanıtın geçtiği sınıflar (kod kanıtlarında). Kaynağı karartılmış mı diye bakmak için. */
    val sources: List<String>? = null,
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
    /** V12: zararlı yazılım belirtisi değil, gizlilik notu (puana en fazla küçük bir pay katar). */
    val informational: Boolean = false,
    /** V22: kanıtın tamamı karartılmış (adı kısaltılmış) sınıflardan ve uygulamada bilinen kütüphaneler var:
     *  bulgu bir reklam/analiz kütüphanesine ait olabilir; ağırlığı yarıya indirilir. Kalıplar yine dikkate alır. */
    val uncertainOrigin: Boolean = false,
)
