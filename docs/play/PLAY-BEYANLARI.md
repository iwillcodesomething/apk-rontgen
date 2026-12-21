# Play Console beyanları — APK Röntgen 1.0.0 (Play sürümü)

Bu dosya Play Console'daki formlara yapıştırılacak hazır yanıtlardır. Formları doldurmak, onay kutularını işaretlemek ve
uygulamayı yüklemek **Ekrem'in adımıdır**; burada yalnızca metin hazırlanır. Yanıtlar Play sürümünün birleşik manifestine
göre yazıldı (izinler: `QUERY_ALL_PACKAGES`, `REQUEST_DELETE_PACKAGES`; internet, VPN ve kurma izni yok).

## 1. Gizlilik politikası adresi
Taslak PR main'e birleştirildikten sonra:
`https://github.com/iwillcodesomething/apk-rontgen/blob/main/docs/play/gizlilik-politikasi.md`
"İletişim" satırına Play Console'daki geliştirici e-postası yazılmalı.

## 2. Veri güvenliği (Data safety)
| Soru | Yanıt |
|---|---|
| Uygulama gerekli kullanıcı verisi türlerinden herhangi birini topluyor veya paylaşıyor mu? | **Hayır** |
| (Bilgi) Neden? | Tüm işlem cihazda; uygulamanın INTERNET izni yok. Play'in tanımına göre yalnızca cihazda işlenen ve cihazdan çıkmayan veri "toplanan veri" sayılmaz. |
| Veriler aktarım sırasında şifreleniyor mu? | Aktarım yok (form "hayır" yanıtından sonra bu soruyu sormaz). |
| Kullanıcı verilerinin silinmesini isteyebilir mi? | Toplanan veri yok; tarama geçmişi uygulama içinden silinebilir. |

## 3. Uygulama izinleri — QUERY_ALL_PACKAGES beyanı
**Açık karar (Ekrem):** Play bu izni "virüsten koruma / güvenlik" uygulamalarına beyanla veriyor. Seçenekler PR raporunda.
Beyan seçilirse kullanılacak metin:

- Kategori: **Antivirus / security / device scanning (güvenlik taraması)**
- Açıklama (EN): "APK Röntgen is an on-device security scanner. Its core feature scans every installed app (including apps without a
  launcher icon, where hidden malware often sits) for risky permissions, trackers and suspicious code, and shows a risk level with
  evidence. Package visibility is required to list and read the installed APKs. The app has no INTERNET permission; the app list and
  all results stay on the device."
- Açıklama (TR): "APK Röntgen cihaz üzerinde çalışan bir güvenlik tarayıcısıdır. Ana işlevi, kurulu tüm uygulamaları (zararlı
  yazılımların sıkça saklandığı simgesiz uygulamalar dahil) riskli izinler, takipçiler ve şüpheli kod açısından taramak ve risk
  seviyesini kanıtıyla göstermektir. Kurulu APK'leri listelemek ve okumak için paket görünürlüğü gerekir. Uygulamanın INTERNET izni
  yoktur; uygulama listesi ve tüm sonuçlar cihazda kalır."
- Video (isteniyorsa): "Kurulu uygulamaları tara" ekranının kısa ekran kaydı (Ekrem kaydeder).

## 4. Diğer izinler ve özellikler
- `REQUEST_DELETE_PACKAGES`: normal izin, beyan gerekmez. Yalnızca Android'in kaldırma onay ekranını açar.
- VpnService: **Play sürümünde yok** ("İnternetsiz çalıştır" yalnızca GitHub sürümünde). VPN beyanı gerekmez.
- `REQUEST_INSTALL_PACKAGES`: **Play sürümünde yok.** Beyan gerekmez.
- Cihaz yöneticisi: Uygulama cihaz yöneticisi değildir; yalnızca kendi oluşturduğu iş profilinin profil sahibidir (Android'in
  standart iş profili kurulumu). Play'in "Device Administrator" beyanı cihaz yöneticisi API'leri içindir; gerekirse açıklama:
  "The app creates an optional Android work profile (an isolated space) and acts only as that profile's owner to restrict
  permissions of apps the user places there. It does not administer the user's personal profile."
- Erişilebilirlik hizmeti, konum, kişiler, SMS, arama kaydı: **kullanılmıyor.**

## 5. Uygulama erişimi (App access)
"Tüm işlevler özel erişim olmadan kullanılabilir." Hesap, giriş veya abonelik yok.

## 6. Reklamlar
"Uygulamamda reklam yok."

## 7. İçerik derecelendirmesi (anket yanıtları)
Kategori: **Araç / Yardımcı program (Utility)**. Şiddet, cinsellik, küfür, kumar, uyuşturucu: hayır. Kullanıcılar arası etkileşim
veya içerik paylaşımı: hayır (paylaşım yalnızca kullanıcının kendi raporunu Android paylaşım menüsüyle göndermesidir).
Konum paylaşımı: hayır. Dijital ürün satın alma: hayır. Beklenen sonuç: 3+/Herkes.

## 8. Hedef kitle
18 yaş ve üzeri önerilir (güvenlik aracı; çocuklara yönelik değil). "Uygulama çocukların ilgisini çekebilir mi?" → Hayır.

## 9. Haber uygulaması / Sağlık / Finans / Devlet
Hepsi: **Hayır.**

## 10. Hedef API seviyesi
targetSdk 36. Play'in yeni uygulamalar için hedef API şartı karşılanıyor (kontrol: Play Console uyarısı yoksa sorun yok).
