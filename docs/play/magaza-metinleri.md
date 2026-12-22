# Mağaza metinleri — APK Röntgen 1.0.0

Karakter sınırları: ad 30, kısa açıklama 80, tam açıklama 4000. Metinler "kesin güvenli" demez (değişmez kural 3).

## Türkçe (tr-TR)
**Ad (12):** APK Röntgen

**Kısa açıklama (≤80):** APK'leri cihazında incele: riskli izin, takipçi ve şüpheli kodu kanıtıyla gör.

**Tam açıklama:**
APK Röntgen, bir uygulamayı kurmadan önce ne yaptığını görmeni sağlar. Tüm analiz telefonunda yapılır: uygulamanın internet izni
yoktur, hiçbir dosya, liste veya sonuç cihazından çıkmaz.

Neler yapar?
• APK dosyasını veya kurulu bir uygulamayı tarar; 0–100 arası risk puanı ve düz Türkçe rapor verir.
• Her bulguyu kanıtıyla gösterir: hangi izin, hangi sınıf, hangi metin, hangi adres.
• Riskli izinleri, reklam ve takip kütüphanelerini, erişilebilirlik ve cihaz yöneticisi kötüye kullanımını, şüpheli kod
  davranışlarını (dinamik kod yükleme, root arama, SMS ve arama işlemleri gibi) tespit eder.
• İmza sertifikasını gösterir; aynı uygulamanın imzası değişirse uyarır.
• Güncellemeden sonra nelerin değiştiğini (yeni izinler, yeni takipçiler, puan farkı) karşılaştırır.
• Kurulu uygulamaların tamamını toplu tarar.
• İstersen raporu PDF veya metin olarak paylaşırsın.
• Yalıtılmış alan: Android'in iş profiliyle ayrı bir alan kurar; şüpheli uygulamayı orada, kişisel verilerinden ayrı denersin
  ve izinlerini engellersin.

Sınırlar: APK Röntgen statik analiz yapar. Bir uygulamanın "kesin güvenli" olduğunu söyleyemez; risk seviyesini ve gerekçesini
verir. Şifrelenmiş veya sonradan indirilen kodu göremeyebilir.

Gizlilik: Reklam yok, takip yok, hesap yok, internet izni yok.

## English (en-US)
**Name (12):** APK Röntgen

**Short description (≤80):** Inspect APKs on your device: risky permissions, trackers and code, with proof.

**Full description:**
APK Röntgen shows you what an app does before you install it. All analysis runs on your phone: the app has no internet permission,
and no file, list or result ever leaves your device.

What it does
• Scans an APK file or an installed app and gives a 0–100 risk score with a plain-language report.
• Shows the evidence for every finding: which permission, which class, which string, which address.
• Detects risky permissions, ad and tracking libraries, accessibility and device-admin abuse, and suspicious code behaviour
  (dynamic code loading, root checks, SMS and call actions and more).
• Shows the signing certificate and warns if an app's signature changes.
• Compares versions after an update (new permissions, new trackers, score change).
• Scans all installed apps in one go.
• Lets you share a report as PDF or text if you want.
• Isolated space: sets up a separate area with Android's work profile, so you can try a suspicious app away from your personal
  data and block its permissions.

Limits: APK Röntgen performs static analysis. It cannot say an app is "definitely safe"; it gives a risk level and the reasons.
It may not see encrypted code or code downloaded later.

Privacy: No ads, no tracking, no account, no internet permission.

## Görseller (Ekrem'in adımı)
- Simge 512×512 PNG (uygulama simgesinden), öne çıkan görsel 1024×500.
- En az 2 telefon ekran görüntüsü (öneri: ana ekran, rapor, bulgu kanıtı, yalıtılmış alan) ve isteğe bağlı 7"/10" tablet görüntüleri
  (Tab S10+). S25+ ve Tab S10+ üzerinde güç + ses kısma ile alınabilir.
