# Durum

**Son güncelleme:** 2026-12-21

## Şu an
- V0 (0.0.1): dal `v0-iskelet`, taslak PR #1.
- V1 (0.1.0): manifest + imza + izin analizi, rapor ekranı — dal `v1-manifest-imza`, taslak PR (taban: v0-iskelet).
- V2 (0.2.0): DEX taraması, API kalıpları, adresler — dal `v2-dex`, taslak PR (taban: v1-manifest-imza).
- V3 (0.3.0): takipçi/SDK tespiti (kendi listemiz, 60 SDK) — dal `v3-takipci`, taslak PR (taban: v2-dex).
- V4 (0.4.0): risk puanı modeli 1.0, "ne yapmalısın" önerileri, puan açıklaması — dal `v4-puan`, taslak PR (taban: v3-takipci).
- V5 (0.5.0): Paylaş menüsü, çoklu dosya/klasör (SAF), kurulu uygulamalar; root araması yanlış pozitif düzeltmesi — dal `v5-girdiler`, taslak PR (taban: v4-puan).
- V6 (0.6.0): yalıtılmış alan (iş profili), github/play çeşitleri, kural düzeltmeleri — dal `v6-izolasyon`, taslak PR (taban: v5-girdiler).
- V7 (0.7.0): ayıkla ve koru — alanda izin/internet engeli ve alan politikaları, temizlenmiş kopya (manifest + derin DEX, yalnızca GitHub), uygulama içinden alan, tablet düzeni — dal `v7-temizleme`, taslak PR (taban: v6-izolasyon). Eski V7–V10 → V8–V11.
- V8 (0.8.0): tarama geçmişi, sürüm farkı (imza değişimi en üstte), güncellenen kurulu uygulamalar, Geçmiş ekranı — dal `v8-gecmis`, taslak PR (taban: v7-temizleme).
- V9 (0.9.0): İngilizce (sistem diline göre), raporu PDF/metin paylaşma — dal `v9-arayuz`, taslak PR (taban: v8-gecmis).
- V10 (0.10.0): ölçüm aracı (`:rules:measure`), cihazdan "Ölçüm için dışa aktar", docs/olcum.md — dal `v10-olcum`, taslak PR (taban: v9-arayuz). Ağırlık ayarı Ekrem'in cihaz verisini bekliyor.
- V11 (1.0.0): yayın adayı — araç zinciri, Play sürümü politika uyumu, R8, Play AAB (sırla), gizlilik/mağaza metinleri, zararlı örnek ölçüm hattı — dal `v11-yayin`, taslak PR #12 (taban: v10-olcum).
- V13 (1.2.0): ikinci profil olmadan ana telefonda koruma (Shizuku: internet, izin, arka plan, askı; Shizuku yoksa VPN), "Kur ve koru", iş profili isteğe bağlı — dal `v13-koruma`, taslak PR (taban: v12-algilama).
- V12 (1.1.0): zararlı tespiti odaklı puan modeli 2.0 (gizlilik notları ayrı, kütüphane kodu ayıklandı), arka planda toplu tarama — dal `v12-algilama`, taslak PR (taban: v11-yayin). Ekrem şimdilik GitHub sürümüne öncelik veriyor; Play bekleyebilir.
- Ekrem: V6'ya kadar durmadan devam (2026-12-20). Durma noktaları: GPL kod kopyalama, V6 başı Play/REQUEST_INSTALL_PACKAGES kararı.

## Sıradaki adım
- Ekrem'in Galaxy S25+ ve Tab S10+ denemesi: docs/S25-DENEME.md (alan, VPN ve temiz kopya yalnızca cihazda denenebilir).
- V7 cihaz sonuçları gelince düzeltmeler ara sürüm olarak (0.7.x / 0.8.x).
- Ekrem: docs/ANAHTARLAR.md komutları (test anahtarı sırrı + Play yükleme anahtarı), S25-DENEME.md M bölümü, Play Console yüklemesi.

## Bekleyenler
- Pulsar TV APK'si: Ekrem kanala ekleyecek. Gelince fikstür çıkarılacak (`fixtures/pulsartv/`), ikili repoya girmez.
- Repo açık (Ekrem, 2026-12-20). Sabit link: releases/latest/download/apk-rontgen.apk
- Test imzası rotasyonu: Ekrem'in kararı bekleniyor (KARARLAR.md).
- Play sürümünde QUERY_ALL_PACKAGES beyanla tutuluyor (Ekrem, 2026-12-21). VpnService Play sürümünden çıkarıldı.
- Zararlı örnek ölçümü için abuse.ch (MalwareBazaar) hesabı ve MALWAREBAZAAR_AUTH_KEY sırrı: Ekrem'in kararı.
