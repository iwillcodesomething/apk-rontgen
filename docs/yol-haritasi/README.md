# Yol haritası (V0 → V11)

| Sürüm | Sürüm adı | Konu | Durum |
|---|---|---|---|
| V0 | 0.0.x | İskelet, modüller, CI, proje hafızası | tamam (PR #1) |
| V1 | 0.1.x | Manifest + imza + izin analizi, ilk rapor ekranı | tamam |
| V2 | 0.2.x | DEX taraması, tehlikeli API kalıpları, gömülü adresler | tamam |
| V3 | 0.3.x | Takipçi/SDK tespiti (çevrimdışı imza listesi) | tamam |
| V4 | 0.4.x | Risk puanı modeli, sade Türkçe rapor, öneriler | tamam |
| V5 | 0.5.x | Paylaş menüsü, indirilenler (SAF), kurulu uygulamalar | tamam |
| V6 | 0.6.x | İzolasyon: iş profili, dondur/sil, Güvenli Klasör | tamam (telefonda deneme bekleniyor) |
| V7 | 0.7.x | Ayıkla ve koru: alanda izin/internet engeli, temizlenmiş kopya (manifest + DEX), tablet | tamam (telefonda deneme bekleniyor) |
| V8 | 0.8.x | Güncelleme farkı, tarama geçmişi | tamam (telefonda deneme bekleniyor) |
| V9 | 0.9.x | Arayüz cilası, PDF/metin paylaşım, İngilizce | tamam (telefonda deneme bekleniyor) |
| V10 | 0.10.x | Yanlış pozitif ölçümü ve ayarı | ölçüm aracı tamam; ayar cihaz verisini bekliyor |
| V13 | 1.2.0 | İkinci profil olmadan ana telefonda koruma (Shizuku), iş profili isteğe bağlı | cihaz denemesi bekliyor |
| V12 | 1.1.0 | Zararlı tespiti odaklı puan (model 2.0), arka planda tarama | cihaz denemesi bekliyor |
| V11 | 1.0.0 | Play Store hazırlığı, kalıcı yayın imzası | yayın adayı hazır; anahtarlar, Play yüklemesi ve cihaz denemesi Ekrem'de |

## Ortak kurallar (her sürüm)
- Her sürüm kendi dalında (`vN-...`) ve taslak PR olarak gelir; main'e birleştirme Ekrem'in açık onayıyla.
- Sürüm numarası: VN → `0.N.k`, ara düzeltmeler `k` artırır. `versionCode = ana*10000 + N*100 + k`.
- Her sürüm ve her ara düzeltme: GitHub Actions'ta test + imzalı test APK'si (`apk-rontgen-<sürüm>-test.apk`).
- Kabul ölçütü olarak her sürümün testleri yeşil olmalı; Pulsar TV fikstür testi geldiği andan itibaren her sürümde koşar.
- INTERNET izni yok: CI, derlenen APK'nin izin listesini kontrol eder, INTERNET görürse kırmızıya düşer.
