# APK Röntgen 2.0.0 (GitHub sürümü) — sürüm notları

Telefonda, internet bağlantısı olmadan çalışan APK güvenlik incelemesi ve koruma. Uygulamanın INTERNET izni yoktur;
incelenen dosya, özeti veya rapor telefondan çıkmaz. Takip, analitik veya reklam bileşeni yoktur.

## Neler var
- **İnceleme:** izinler, imza, bileşenler, kod (DEX), gömülü adresler, takipçiler; her bulgu kanıtıyla (hangi izin / sınıf / metin / adres).
- **Zararlı tespiti odaklı puan (model 2.1):** gizlilik notları puanı az etkiler; zararlı belirtileri belirler. Kurulum kaynağı (Play veya dosya) puanı değiştirmez.
- **Zararlı davranış kalıpları:** banka truva atı, dropper, casus yazılım, abonelik dolandırıcılığı, cihaz yöneticisi kötüye kullanımı.
- **Açıklanabilir rapor:** "Neden bu sonuç?" — karar → kalıp → bulgu → kanıt. Metin/PDF paylaşımı aynı zinciri içerir.
- **Toplu tarama:** klasör, çoklu dosya, kurulu uygulamalar; arka planda sürer (bildirimle, durdurulabilir).
- **Kurulumda otomatik tarama:** yeni kurulan/güncellenen uygulama taranır, sonuç bildirimle gelir (Hakkında'dan kapatılabilir).
- **Ana telefonda koruma (Shizuku):** internet, izinler, arka planda çalışma, askıya alma; toplu kaldır / geri al / askıya al; yeniden başlatma bildirimi. Shizuku yoksa yerel VPN ile internet kesme. İş profili isteğe bağlı.
- **Temizlenmiş kopya:** manifest düzeyinde temizlenmiş, yerelde imzalanmış kopya (önce/sonra puanı).
- **İmzalı çevrimdışı kural paketi:** kurallar APK'yi yeniden kurmadan dosyadan güncellenir (ECDSA P-256, geri alma korumalı).
- **Geçmiş ve sürüm farkı:** imza değişimi uyarısı; ölçüm için dışa aktarma.
- Türkçe/İngilizce, tablet için iki bölmeli düzenler.

## Sınırlar
Statik analizdir: sonradan indirilen, şifrelenmiş veya paketlenmiş kod ve yerel (C/C++) kütüphanelerin içi görülemez.
Rapor güvenlik garantisi vermez; risk seviyesini ve gerekçesini gösterir.

## Açık kalanlar
- Cihaz denemeleri (S25-DENEME.md): Shizuku koruması, One UI'da internet engeli, otomatik tarama bildirimleri, yeniden başlatma bildirimi, tablet düzeni.
- V16 ağırlık ayarı: telefondan ölçüm verisi gelince.
- İmza: GitHub sürümü test anahtarıyla imzalı (GitHub sırrı). Kural paketi anahtarı sırrı tanımlanmadıysa paket herkese açık test anahtarıyla imzalıdır.

## Lisanslar
Tüm açık kaynak bileşenler ve lisansları: uygulama içinde "Lisanslar" ekranı ve docs/KARARLAR.md. GPL kod yok.
