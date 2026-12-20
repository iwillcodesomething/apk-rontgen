# Durum

**Son güncelleme:** 2026-12-20

## Şu an
- V0 (0.0.1): dal `v0-iskelet`, taslak PR #1.
- V1 (0.1.0): manifest + imza + izin analizi, rapor ekranı — dal `v1-manifest-imza`, taslak PR (taban: v0-iskelet).
- V2 (0.2.0): DEX taraması, API kalıpları, adresler — dal `v2-dex`, taslak PR (taban: v1-manifest-imza).
- V3 (0.3.0): takipçi/SDK tespiti (kendi listemiz, 60 SDK) — dal `v3-takipci`, taslak PR (taban: v2-dex).
- V4 (0.4.0): risk puanı modeli 1.0, "ne yapmalısın" önerileri, puan açıklaması — dal `v4-puan`, taslak PR (taban: v3-takipci).
- V5 (0.5.0): Paylaş menüsü, çoklu dosya/klasör (SAF), kurulu uygulamalar; root araması yanlış pozitif düzeltmesi — dal `v5-girdiler`, taslak PR (taban: v4-puan).
- V6 (0.6.0): yalıtılmış alan (iş profili), github/play çeşitleri, kural düzeltmeleri — dal `v6-izolasyon`, taslak PR (taban: v5-girdiler).
- Ekrem: V6'ya kadar durmadan devam (2026-12-20). Durma noktaları: GPL kod kopyalama, V6 başı Play/REQUEST_INSTALL_PACKAGES kararı.

## Sıradaki adım
- Ekrem'in Galaxy S25+ denemesi: docs/S25-DENEME.md (iş profili akışı yalnızca telefonda denenebilir).
- V7: güncelleme farkı ve tarama geçmişi — Ekrem V6'da durmamızı istedi; devam onayı bekleniyor.

## Bekleyenler
- Pulsar TV APK'si: Ekrem kanala ekleyecek. Gelince fikstür çıkarılacak (`fixtures/pulsartv/`), ikili repoya girmez.
- Repo açık (Ekrem, 2026-12-20). Sabit link: releases/latest/download/apk-rontgen.apk
- Test imzası rotasyonu: Ekrem'in kararı bekleniyor (KARARLAR.md).
