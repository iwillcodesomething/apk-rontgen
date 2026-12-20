package com.apkrontgen.core.i18n

/**
 * V9 dil seçimi: Türkçe (varsayılan) ve İngilizce. Uygulama açılışta sistem diline göre ayarlar:
 * sistem dili Türkçe ise Türkçe, değilse İngilizce. Metinler kaynakta yan yana yazılır: `t("Türkçe", "English")`.
 */
object Tr {
    @Volatile var lang: String = "tr"

    val isEnglish: Boolean get() = lang == "en"

    fun t(tr: String, en: String): String = if (lang == "en") en else tr

    /** Sistem dilinden seçim. */
    fun fromLocale(language: String?): String = if (language.equals("tr", ignoreCase = true)) "tr" else "en"
}

/** Kısa yol. */
fun t(tr: String, en: String): String = Tr.t(tr, en)
