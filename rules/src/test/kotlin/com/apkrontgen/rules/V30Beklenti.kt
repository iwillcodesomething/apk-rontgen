package com.apkrontgen.rules

/**
 * V30 (model 3.0, kanıt kapısı): yazar fikstürlerinde beklenen sonuçlar tek yerde. "Yüksek" ve üstü artık bir zararlı
 * davranış kalıbı ister; kalıplar da bir kötü niyet işareti (komuta adresi, banka hedef listesi, kod paylaşım sitesi,
 * güncelleme kaynağı, kripto adresi, kurtarma ifadesi taraması) ister. İşareti olmayan fikstürler "Orta"da kalır;
 * bu düşüş gizlenmez, nedeniyle burada ve docs/degerlendirme.md'de yazılıdır.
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
    )

    /** V30'da Yüksek'ten düşenler ve nedeni (kötü niyet işareti yok; yalnızca yetki ve yaygın kod özelliği birleşimi). */
    val dusen = mapOf(
        "kalip/abonelik" to "SMS + web köprüsü + operatör denetimi; komuta adresi veya hedef listesi yok",
        "kalip/casus" to "hassas veri izinleri + simge gizleme; komuta adresi yok",
        "kalip/yonetici-fidye" to "cihaz yöneticisi + kilitleme/silme + bindirme; komuta adresi yok",
        "kalip2/abonelik-joker" to "SMS + web köprüsü + operatör denetimi; komuta adresi yok",
        "kalip2/arama-korsani" to "arama servisi + erişilebilirlik + simge gizleme; banka hedef listesi yok",
        "kalip2/kilitleyici" to "cihaz yöneticisi + kilitleme + bindirme; komuta adresi yok",
        "kalip2/sms-solucani" to "SMS okuma/gönderme + rehber; komuta adresi yok",
        "kalip2/takip-yazilimi" to "konum, mikrofon, SMS, bildirim + simge gizleme; komuta adresi yok",
        "sentetik/tehlikeli" to "çok sayıda yetki; komuta adresi veya hedef listesi yok",
        "kalip2/reklam-tiklayici" to "dokunma üretimi + reklam + simge gizleme; komuta adresi yok",
    )
}
