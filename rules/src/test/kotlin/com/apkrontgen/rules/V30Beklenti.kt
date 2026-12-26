package com.apkrontgen.rules

/**
 * V30 (model 3.0, kanıt kapısı): yazar fikstürlerinde beklenen sonuçlar tek yerde. "Yüksek" ve üstü artık bir zararlı
 * davranış kalıbı ister; kalıplar da bir kötü niyet işareti (komuta adresi, banka hedef listesi, kod paylaşım sitesi,
 * güncelleme kaynağı, kripto adresi, kurtarma ifadesi taraması) ister. İşareti olmayan fikstürler "Orta"da kalır;
 * bu düşüş gizlenmez, nedeniyle burada ve docs/degerlendirme.md'de yazılıdır.
 *
 * V31 (model 3.1): düşen on örnekten altısı, aynı sınıfta birlikte görülen davranışla (ör. operatöre göre SMS,
 * kilitleme + şifre değiştirme) yeniden kalıba girdi; bu işaretler temiz geliştirme kümelerinde hiç görülmedi.
 * Kalan dördü mevcut olgularla meşru uygulamalardan ayrılamıyor ("yakalanamıyor").
 */
object V30Beklenti {
    /** Hâlâ Yüksek+ ve beklenen kalıp. */
    val yuksek = mapOf(
        "kalip/banka-truva" to "PAT_BANKER",
        "kalip/dropper" to "PAT_DROPPER",
        "kalip2/sahte-guncelleme" to "PAT_DROPPER",
        "kalip2/gizli-yukleyici" to "PAT_STAGED_LOADER",
        "kalip2/uzaktan-kontrol" to "PAT_BANKER",
        "kalip2/kurtarma-ifadesi-hirsizi" to "PAT_SEED_STEALER",
        "kalip2/nfc-aktarma" to "PAT_NFC_RELAY",
        "kalip2/pano-korsani" to "PAT_CLIPPER",
        "sentetik/riskli" to "PAT_DROPPER",
        // V31: aynı sınıfta davranış birleşimi
        "kalip/abonelik" to "PAT_SUBSCRIPTION",
        "kalip/yonetici-fidye" to "PAT_ADMIN_ABUSE",
        "kalip2/kilitleyici" to "PAT_ADMIN_ABUSE",
        "kalip2/reklam-tiklayici" to "PAT_AD_FRAUD",
        "kalip2/arama-korsani" to "PAT_CALL_HIJACK",
        "sentetik/tehlikeli" to "PAT_ROOT_LOADER",
    )

    /** V30'da Yüksek'ten düşen ve V31'de de mevcut olgularla meşru uygulamalardan ayrılamayanlar ("yakalanamıyor"), nedeniyle. */
    val dusen = mapOf(
        "kalip/casus" to "hassas veri izinleri + bileşen kapatma + ses kaydı; Google uygulaması (velvet) da aynı birleşimi taşıyor, başlatıcı simgesini gizleme kanıtı temiz uygulamaların 9'unda da var",
        "kalip2/abonelik-joker" to "operatör okuma, web köprüsü, dinamik kod ve bildirim dinleyici ayrı sınıflarda; aynı dört özellik GmsCore ve Google uygulamasında da var",
        "kalip2/sms-solucani" to "rehberden SMS'e aynı kod yolu fikstürde yok (çıkarıcı V31'de topluyor, fikstür eski); izin birleşimi Google uygulamalarında da var",
        "kalip2/takip-yazilimi" to "konum, mikrofon, SMS, bildirim + bileşen kapatma ayrı sınıflarda; Google uygulaması (velvet) da aynı birleşimi taşıyor",
    )
}
