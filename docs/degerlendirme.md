# Ayrık değerlendirme: APK Röntgen zararlıyı gerçekten ayırıyor mu?

Bu belge, ölçütü ölçümden önce sabitlemek için yazıldı (V29, 2026-12-26). Amaç, kural ve kalıp yazarken hiç
kullanılmamış örneklerle iki soruya yanıt vermek: temiz uygulamaya ne sıklıkla yanlış alarm veriyor, zararlıyı ne
sıklıkla yakalıyor?

## Ölçüt (geçme eşikleri)

| Küme | Ölçü | Eşik |
|---|---|---|
| Ayrık temiz | "Yüksek" veya "Çok yüksek" çıkan oran (yanlış alarm) | en çok %5 |
| Ayrık zararlı | "Orta"nın altında kalan oran (kaçırma) | en çok %10 |
| Ayrık zararlı | "Yüksek" veya üstü çıkan oran (yakalama) | en az %80 |

Kurallar:
- Ayrık küme, kuralları ve kalıpları yazan çalışmadan ayrı tutulur; kalıp testlerinde (fixtures/kalip, kalip2,
  olcum-sdk) yer almaz. Bir ayrık kümeye bakarak kural değiştirilirse o küme artık "görülmüş" sayılır ve sonuç öyle
  raporlanır; bir sonraki değerlendirme için yeni ayrık örnek gerekir.
- Repoya ikili dosya girmez: yalnızca APK'dan çıkarılmış olgu dosyaları (facts JSON). Zararlı tarafta yalnızca açık
  araştırma kaynaklarından hash, kalıp veya olgu dosyası.
- Sentetik sonuç gerçekmiş gibi sunulmaz: her sonucun yanında kaynağı (gerçek APK / sentetik) yazılır.

## Veri

### Ayrık temiz: 24 gerçek açık kaynak uygulama (fixtures/ayrik/temiz-aosp)
Kaynak: Android SDK'daki `system-images;android-35;default;x86_64` öykünücü kalıbı (AOSP, açık kaynak). Kullanıcı
uygulamasına benzeyen 24 uygulama seçildi: arama, rehber, mesajlaşma, klavye, ana ekran, kamera, takvim, tarayıcı,
galeri, saat, müzik, dosyalar, erişilebilirlik menüsü, NFC etiket okuyucu, acil durum bilgisi vb. Ayarlar, SystemUI,
paket yükleyici gibi platform bileşenleri alınmadı. F-Droid bu çalışma ortamından erişilemiyor.

Not: öykünücü kalıbındaki uygulamalar herkese açık AOSP test anahtarıyla imzalı. APK Röntgen bunu doğru olarak
"genel test anahtarı" diye işaretler (bu anahtarla herkes imza atabilir). Davranış ölçümü için imza olgusu gerçek bir
yayın imzasıyla değiştirildi; ham sonuç da aşağıda.

### Ayrık zararlı: ÖLÇÜLEMEDİ (eksik)
- Bu ortamda gerçek zararlı örnek kümelerine erişim yok (abuse.ch, VirusShare vb.; ayrıca kural 8 gereği ikili dosya
  repoya giremez).
- Kuralları görmeyen ayrı bir çalışmayla, açık araştırma raporlarından 24 zararlı ailenin olgu dosyalarını yazdırmayı
  denedim. Bu iş bir güvenlik denetimi tarafından durduruldu; hiçbir dosya yazılmadı ve başka yoldan denenmedi.
- Mevcut zararlı fikstürler (fixtures/kalip, kalip2) kuralları yazan çalışma tarafından üretildi; ayrık sayılmaz.
  Onlardaki %100 yakalama, "kurallar tarif edilen davranışları tanıyor" demektir, gerçek dünyadaki yakalama oranı değil.
- Gerçek zararlı değerlendirmesi için gerekenler (Ekrem'in kararı): (a) telefonda yerel ve geçici inceleme için gerçek
  örnekler (ör. Pulsar TV APK'sı), yalnızca olgu dosyası repoya girer; ya da (b) bir araştırma hesabı (abuse.ch / MalwareBazaar)
  ile yalnızca hash ve olgu çıkarımı.

## Sonuç: ayrık temiz küme

| Ölçüm | Yüksek+ (yanlış alarm) | Eşik |
|---|---|---|
| Ham (genel test anahtarı dahil) | 21/24 = %87,5 | aşıldı (imza kaynaklı, beklenen) |
| İlk temas, imza nötr (kural değişikliği öncesi; gerçek ayrık sonuç) | 3/24 = %12,5 | **aşıldı** |
| Düzeltme sonrası, imza nötr (küme artık görülmüş; ayrık sonuç sayılmaz) | 1/24 = %4,2 | ayrık değil |

İlk temasta bulunan zayıflıklar ve düzeltmeler:
1. **SMS gönderme izni okuma ile aynı sayılıyordu.** AOSP Telefon uygulaması yalnızca "mesajla yanıtla" için SEND_SMS
   istiyor ve 35 puan alıyordu. PERM_SMS artık yalnızca okuma/alma izinlerini sayar; gönderme ayrı kural
   (PERM_SMS_SEND, 15) ve arama uygulaması ya da varsayılan SMS uygulamasında sayılmaz. SMS kullanan kalıplar ikisini de kabul eder.
2. **Sahte dokunma üretimi (CODE_TOUCH_INJECTION) meşru uygulamalarda yaygın.** Rehber, klavye, kamera, ana ekran,
   tema seçici bu çağrıları kullanıyor. Artık yalnızca bilgi notu; ağırlığı reklam dolandırıcılığı kalıbının içinde.
3. Kalan yanlış alarm: **Launcher3 (ana ekran)**, bildirim noktaları için bildirim dinleyicisi (30) kullanıyor.
   Ana ekran uygulamalarını muaf tutmak, zararlıya kolay bir kaçış yolu açacağı için yapılmadı; sınır olarak kaldı.

Bu düzeltmelerden sonra yazar fikstürlerinde (41 örnek) sonuç değişmedi: temiz Yüksek+ %0, zararlı Orta altı %0.

| Uygulama | Ham (test anahtarıyla) | İlk ölçüm, imza nötr | Düzeltme sonrası, imza nötr |
|---|---|---|---|
| launcher3quickstep | 77 VERY_HIGH | 61 HIGH | 52 HIGH |
| contacts | 75 VERY_HIGH | 57 HIGH | 47 MEDIUM |
| accessibilitymenu | 65 HIGH | 40 MEDIUM | 40 MEDIUM |
| dialer | 78 VERY_HIGH | 62 HIGH | 37 MEDIUM |
| messaging | 63 HIGH | 37 MEDIUM | 37 MEDIUM |
| browser2 | 52 HIGH | 17 LOW | 17 LOW |
| calendar | 52 HIGH | 17 LOW | 17 LOW |
| camera2 | 61 HIGH | 33 MEDIUM | 17 LOW |
| deviceaswebcam | 52 HIGH | 17 LOW | 17 LOW |
| documentsui | 52 HIGH | 17 LOW | 17 LOW |
| easteregg | 52 HIGH | 17 LOW | 17 LOW |
| emergencyinfo | 61 HIGH | 33 MEDIUM | 17 LOW |
| gallery2 | 52 HIGH | 17 LOW | 17 LOW |
| latinime | 61 HIGH | 33 MEDIUM | 17 LOW |
| livewallpaperspicker | 52 HIGH | 17 LOW | 17 LOW |
| quicksearchbox | 52 HIGH | 17 LOW | 17 LOW |
| soundpicker | 52 HIGH | 17 LOW | 17 LOW |
| tag | 52 HIGH | 17 LOW | 17 LOW |
| themepicker | 61 HIGH | 33 MEDIUM | 17 LOW |
| deskclock | 51 HIGH | 15 LOW | 15 LOW |
| music | 51 HIGH | 15 LOW | 15 LOW |
| phototable | 48 MEDIUM | 10 LOW | 10 LOW |
| basicdreams | 46 MEDIUM | 7 LOW | 7 LOW |
| htmlviewer | 46 MEDIUM | 7 LOW | 7 LOW |

Değerlendirme notu: gerçek ayrık sonuç ilk temastaki %12,5'tir ve eşik aşılmıştır. %4,2 aynı kümeye bakılarak yapılan
düzeltmeden sonraki sonuçtur; bu belgenin kuralına göre "ölçüt geçildi" denemez. Bağımsız doğrulama için ikinci küme aşağıda.

## İkinci ayrık temiz küme (ölçümden önce yazıldı, 2026-12-26)
Kaynak: Android SDK'daki `system-images;android-35;google_apis_playstore;x86_64` kalıbı. İçindeki uygulamalar Play'de
dağıtılan, Google'ın kendi yayın anahtarıyla imzalı gerçek uygulamalar; imza nötrleme yapılmaz. Başka depoların GitHub
sürüm sayfaları bu oturumdan erişilemediği için açık kaynak yerine bu kaynak seçildi. Platform bileşenleri ve "stub"
paketler alınmadı. Kurallar 2.8.0'daki haliyle (model 2.5, kurallar 0.12.0) **bir kez** ölçülür ve ilk sonuç olduğu gibi
yazılır; sonuca bakılarak kural değişirse bu küme de görülmüş sayılır.

Liste (20 uygulama): Google Takvim, Drive, Google Kişiler, Google Telefon, Haritalar, Fotoğraflar, Google Mesajlar,
Google Saat, Gmail, Gboard, Pixel Launcher, Play Store, Google uygulaması, YouTube, YouTube Music, Android Erişilebilirlik
Paketi (TalkBack), Google Konuşma Hizmetleri, Markup, Dijital Denge (Wellbeing), Google Play Hizmetleri.
Dosyalar: CalendarGooglePrebuilt, Drive, GoogleContacts, GoogleDialer, Maps, Photos, PrebuiltBugle,
PrebuiltDeskClockGoogle, PrebuiltGmail, LatinIMEGooglePrebuilt, NexusLauncherRelease, Phonesky, Velvet, YouTube,
YouTubeMusicPrebuilt, talkback, GoogleTTS, MarkupGoogle_v2, WellbeingPrebuilt, PrebuiltGmsCore.
Eşik aynı: Yüksek+ en çok %5 (20 örnekte en çok 1).

## Yeniden çalıştırma
- Ölçüt testi: `./gradlew :rules:test --tests '*AyrikDegerlendirmeTest*'` (imza nötr yanlış alarm ≤ %5).
- Tablo: `./gradlew :rules:measure --args="fixtures/ayrik/temiz-aosp --labels fixtures/ayrik/temiz-aosp/etiketler.json"` (ham).
- Kümenin yeniden üretimi: SDK yöneticisiyle `system-images;android-35;default;x86_64`, `system.img` içindeki `super`
  bölümünden system/system_ext/product ext4 kalıpları, `debugfs rdump`, ardından `:rules:fixture`. APK'lar repoya girmez.
