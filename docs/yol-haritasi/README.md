# Yol haritası (V0 → V21)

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
| V12 | 1.1.0 | Zararlı tespiti odaklı puan (model 2.0), arka planda tarama | cihaz denemesi bekliyor |
| V13 | 1.2.0 | İkinci profil olmadan ana telefonda koruma (Shizuku), iş profili isteğe bağlı | cihaz denemesi bekliyor |
| V11 | 1.0.0 | Play Store hazırlığı, kalıcı yayın imzası | yayın adayı hazır; anahtarlar, Play yüklemesi ve cihaz denemesi Ekrem'de |
| V14 | 1.3.0 | Cihaz geri bildirim turu, main'e geçiş planı | tamam (PR #15); cihaz sonuçları bekleniyor |
| V15 | 1.4.0 | Zararlı davranış kalıpları (banka truva atı, dropper, casus, abonelik dolandırıcılığı, cihaz yöneticisi) | tamam |
| V16 | 1.11.0 | Ölçüm kümesi ve ağırlık ayarı | cihaz verisini bekliyor |
| V17 | 1.9.0 | Kurulum/güncellemede otomatik tarama | tamam |
| V18 | 1.7.0 | İmzalı çevrimdışı kural paketi | tamam |
| V19 | 1.8.0 | Açıklanabilir rapor (karar → kalıp → kanıt) | tamam |
| V20 | 1.10.0 | Koruma iyileştirmeleri, tablet düzeni | tamam |
| V21 | 2.0.0 | Kararlı GitHub sürümü (taslak) | taslak sürüm hazır; cihaz denemeleri ve yayımlama Ekrem'de |
| V22 | 2.1.0 | Ölçüm kümesi (gerçek SDK'lı meşru örnekler, yeni zararlı fikstürler) ve ayar | tamam (cihaz verisi hâlâ bekleniyor) |
| V23 | 2.2.0 | Bozuk/kasıtlı bozulmuş APK ve DEX girdilerine dayanıklılık (fuzz, zaman ve bellek sınırı) | tamam |
| V24 | 2.3.0 | Büyük APK ölçümü, bölünmüş APK parçaları, APKS/XAPK/APKM paketleri | tamam |
| V25 | 2.4.0 | Yeni zararlı kalıplar: pano korsanı, kurtarma ifadesi hırsızı, NFC kart aktarma, arama ele geçirme | tamam |
| V26 | 2.5.0 | Test kapsamı: ölçüm ve CI alt sınırı, geçmiş/kural paketi/dosya sınırı mantığı testlenebilir modüllere taşındı | tamam |
| V27 | 2.6.0 | Reklam dolandırıcılığı kalıbı (kendi kendine tıklama), kalıp gruplarında kaynağı belirsiz bulgu ayrımı | tamam |
| V28 | 2.7.0 | Uygulama katmanı testleri (Robolectric + Compose): kural paketi, geçmiş, paylaşım, rapor ekranı | tamam |
| V29 | 2.8.0 | Ayrık değerlendirme: önceden yazılmış ölçüt, 24 gerçek AOSP uygulaması, SMS ve dokunma kurallarında yanlış alarm düzeltmesi | tamam (zararlı kısım eksik) |
| V30 | 2.9.0 | Puanlama yeniden: kanıt kapısı, kötü niyet işaretleri, kripto adres doğrulaması | tamam (yakalama düştü, belgede) |
| V31 | 2.10.0 | Düşen 10 zararlı örnek: aynı sınıfta davranış birleşimi, çıkarıcı genişletmesi | tamam (14/18; 4 örnek yakalanamıyor, belgede) |
| V32 | 2.11.0 | Ölçüm hattı uçtan uca (olgulu dışa aktarma, eksik olgu uyarısı), telefon ölçüm yöntemi, izleme yetkileri rapor dili | tamam |

Sıra: V14 → V15 → V18 → V19 → V17 → V20 → V16 (veri gelince) → V21. Cihaz verisi gerektirmeyenler önce. Sürüm numaraları yapım sırasına göre artar (telefona eski numaralı sürüm üstüne kurulamaz): V17 1.9.0, V20 1.10.0, V16 1.11.0, V21 2.0.0.

## Ortak kurallar (her sürüm)
- Her sürüm kendi dalında (`vN-...`) ve taslak PR olarak gelir; main'e birleştirme Ekrem'in açık onayıyla.
- Sürüm numarası: V0–V10 `0.N.k`, V11'den sonra `1.(N-11).k`, V21 `2.0.0`; ara düzeltmeler `k` artırır. `versionCode = ana*10000 + N*100 + k`.
- Her sürüm ve her ara düzeltme: GitHub Actions'ta test + imzalı test APK'si (`apk-rontgen-<sürüm>-test.apk`).
- Kabul ölçütü olarak her sürümün testleri yeşil olmalı; Pulsar TV fikstür testi geldiği andan itibaren her sürümde koşar.
- INTERNET izni yok: CI, derlenen APK'nin izin listesini kontrol eder, INTERNET görürse kırmızıya düşer.
