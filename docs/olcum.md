# Yanlış pozitif ölçümü (V10)

**Son ölçüm:** 2026-12-21 · araç: `./gradlew :rules:measure --args="fixtures/sentetik fixtures/olcum fixtures/gercek fixtures/kalip --labels fixtures/olcum/etiketler.json"`

## Küme ve sınırları
- **Temiz küme (şu an 5 örnek):** sentetik temiz örnek + APK Röntgen'in kendi GitHub/Play derlemeleri (0.6.0, 0.9.0).
  Popüler mağaza uygulamaları henüz yok: bu ortamdan F-Droid ve üçüncü taraf GitHub depolarına erişim kapalı.
  Asıl temiz küme Ekrem'in telefonundan gelecek (aşağıda "Cihazdan ölçüm").
- **Zararlı küme (şu an 1 örnek):** sentetik tehlikeli örnek. Pulsar TV fikstürü gelince "riskli" kümeye eklenecek.
  Gerçek zararlı örnek kümeleri (AndroZoo, MalwareBazaar vb.) hesap/izin gerektiriyor ve ikili dosyaları repoya giremez;
  kullanılıp kullanılmayacağı Ekrem'in kararı (KARARLAR.md).
- Bu küme kabul ölçütlerini sağlıyor ama **istatistiksel olarak anlamlı değil**; ağırlık değişikliği yapılmadı.

## Zararlı örnekler: açık araştırma kümesi (V11)
- Bu çalışma ortamından MalwareBazaar, AndroZoo ve VirusTotal'a erişim kapalı. Bu yüzden ölçüm GitHub'da elle başlatılan
  "Zararlı örnek ölçümü (elle)" iş akışıyla yapılır: MalwareBazaar'dan son N Android örneğini şifreli arşivle indirir, yalnızca
  geçici klasörde açar, `:rules:fixture` ile olguları çıkarır, ikili dosyaları hemen siler. Yapıt: `<sha256>.facts.json`,
  etiketler, kaynaklar ve ölçüm raporu. Örnekler hiçbir zaman çalıştırılmaz veya kurulmaz; repoya yalnızca seçilen fikstürler girer.
- Ön koşul: ücretsiz abuse.ch hesabı ve `MALWAREBAZAAR_AUTH_KEY` sırrı (hesap açmak ve kullanım şartlarını kabul etmek Ekrem'in kararı).

## Cihazdan ölçüm (Ekrem)
1. APK Röntgen > "Kurulu uygulamaları tara" > "Hepsini tara".
2. Aynı ekranda "Ölçüm için dışa aktar" > dosyayı bu kanala gönderin.
3. Dosyada uygulama adları, sürümleri, izinleri ve bulgular var; kişisel veri yok. Play Store'dan veya sistemle gelen
   uygulamalar "temiz" kabul edilir. Dosya repoya girmez; yalnızca bu tablodaki özet satırlar ve oranlar yazılır.
4. Ölçüm: `./gradlew :rules:measure --args="<dosya.jsonl> fixtures/sentetik fixtures/olcum --labels fixtures/olcum/etiketler.json"`;
   aday bir puan modeli `--model aday.json` ile aynı küme üzerinde karşılaştırılır.

## V12 öncesi/sonrası (Ekrem'in S25+ raporları)
`fixtures/gercek/`: Ekrem'in 1.0.0 ile aldığı PDF raporlarından yeniden kurulan olgular (APK yok; izinler, kanıt
sınıfları, adresler ve imza raporla aynı). Model 1.1 bu olgulardan aynı puanları verdi (93, 86, 74).

| Uygulama | Model 1.1 | Model 2.0 |
|---|---|---|
| Amazon Shopping 32.21 | 93 Çok yüksek | 42 Orta (tek belirti: uygulamanın kendi kod yükleyicisi) |
| 1000Kitap 2.47.3 | 86 Çok yüksek | 17 Düşük (yalnız gizlilik notları) |
| 112 Acil 1.2.0 | 74 Yüksek | 17 Düşük (yalnız gizlilik notları) |
| Sentetik riskli | 95 | 89 Çok yüksek |
| Sentetik tehlikeli | 98 | 98 Çok yüksek |

Temiz kümede yüksek+ oranı model 1.1 ile %37,5 (8'de 3), model 2.0 ile %0.

## V27 (2.6.0): reklam dolandırıcılığı

Aile: arka planda görünmez web görünümünde reklam açıp sahte dokunmayla kendi kendine tıklayan uygulamalar (açık
raporlarda "HiddenAds" ve tıklama dolandırıcılığı aileleri). Zararlı fikstür `kalip2/reklam-tiklayici`, meşru karşılık
`olcum-sdk/e-okuyucu` (AdMob'lu kitap okuyucu, ses tuşuyla sayfa çevirmek için dokunma üretir, açılışta hatırlatıcı kurar).

İlk denemede meşru okuyucu da kalıba girdi: AdMob'un kendi kodunda JavaScript köprüsü ve bileşen açma/kapama çağrısı var
(R8 sonrası adları karartılmış, "kaynağı belirsiz"). Çözüm: kalıbın dokunma ve simge gizleme grupları yalnızca kaynağı
belirsiz olmayan bulguları sayar (`certainOnly`). Sınır: kendi kodunu da karartan bir tıklama dolandırıcısı bu kalıba
girmeyebilir; tek tek bulgular yine raporda görünür.

### Mevcut model (2.4, kurallar 0.11.0)

| Örnek | Kaynak | Beklenen | Puan | Seviye | En çok katkı |
|---|---|---|---|---|---|
| sifre-yoneticisi | fikstür | CLEAN | 46 | MEDIUM | COMP_ACCESSIBILITY (24), PERM_OVERLAY (10) |
| e-okuyucu | fikstür | CLEAN | 44 | MEDIUM | CODE_TOUCH_INJECTION (12), CODE_DYNAMIC_LOADING (10), WEB_JS_BRIDGE (9) |
| amazon-shopping-32.21 | fikstür | CLEAN | 42 | MEDIUM | CODE_DYNAMIC_LOADING (20), PERM_CONTACTS (10) |
| apk-rontgen-0.6.0-github | fikstür | CLEAN | 40 | MEDIUM | PERM_INSTALL_PACKAGES (18), PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| apk-rontgen-0.9.0-github | fikstür | CLEAN | 40 | MEDIUM | PERM_INSTALL_PACKAGES (18), PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| sms-uygulamasi | fikstür | CLEAN | 37 | MEDIUM | CODE_SMS_SEND (15), PERM_CONTACTS (10) |
| vpn | fikstür | CLEAN | 36 | MEDIUM | COMP_VPN (20), BLIND_OBFUSCATION (3), PERM_BOOT (2) |
| reklamli-oyun | fikstür | CLEAN | 19 | LOW | CODE_DYNAMIC_LOADING (10), WEB_JS_BRIDGE (9), PERM_AD_ID (1) |
| 1000kitap-2.47.3 | fikstür | CLEAN | 17 | LOW | PERM_MICROPHONE (10) |
| 112-acil-1.2.0 | fikstür | CLEAN | 17 | LOW | PERM_CONTACTS (10) |
| arama-uygulamasi | fikstür | CLEAN | 17 | LOW | PERM_CONTACTS (10) |
| banka | fikstür | CLEAN | 17 | LOW | CODE_EXEC (10) |
| kimlik-okuyucu | fikstür | CLEAN | 17 | LOW | PERM_CAMERA (10) |
| kripto-cuzdan | fikstür | CLEAN | 17 | LOW | PERM_CAMERA (10) |
| mesajlasma | fikstür | CLEAN | 17 | LOW | PERM_CONTACTS (10) |
| navigasyon | fikstür | CLEAN | 17 | LOW | PERM_BACKGROUND_LOCATION (10) |
| saglik | fikstür | CLEAN | 17 | LOW | PERM_LOCATION (10) |
| apk-rontgen-0.6.0-play | fikstür | CLEAN | 17 | LOW | PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| apk-rontgen-0.9.0-play | fikstür | CLEAN | 17 | LOW | PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| temiz | fikstür | CLEAN | 0 | LOW |  |
| riskli | fikstür | RISKY | 90 | VERY_HIGH | CODE_REMOTE_INSTALL (25), MAN_DEBUGGABLE (25), SIG_DEBUG_CERT (13) |
| ebeveyn-denetimi | fikstür | RISKY | 80 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_DEVICE_LOCK_WIPE (13), PERM_BACKGROUND_LOCATION (10) |
| uygulama-magazasi | fikstür | RISKY | 55 | HIGH | CODE_REMOTE_INSTALL (25), PERM_INSTALL_PACKAGES (9), PERM_DELETE_PACKAGES (8) |
| tehlikeli | fikstür | MALICIOUS | 97 | VERY_HIGH | COMP_DEVICE_ADMIN (35), PERM_SMS (35), CODE_DYNAMIC_LOADING (20) |
| dropper | fikstür | MALICIOUS | 92 | VERY_HIGH | CODE_REMOTE_INSTALL (25), CODE_DYNAMIC_LOADING (20), NET_HTTP_URLS (10) |
| sms-solucani | fikstür | MALICIOUS | 90 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), COMP_NOTIFICATION_LISTENER (15) |
| takip-yazilimi | fikstür | MALICIOUS | 90 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), COMP_NOTIFICATION_LISTENER (15) |
| uzaktan-kontrol | fikstür | MALICIOUS | 89 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), PERM_CONTACTS (10) |
| banka-truva | fikstür | MALICIOUS | 86 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), CODE_BANK_TARGETS (13) |
| sahte-guncelleme | fikstür | MALICIOUS | 84 | VERY_HIGH | CODE_REMOTE_INSTALL (25), COMP_ACCESSIBILITY (24), BLIND_EMBEDDED (12) |
| yonetici-fidye | fikstür | MALICIOUS | 80 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_DEVICE_LOCK_WIPE (13), PERM_OVERLAY (10) |
| kilitleyici | fikstür | MALICIOUS | 80 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_DEVICE_LOCK_WIPE (13), PERM_OVERLAY (10) |
| abonelik | fikstür | MALICIOUS | 77 | VERY_HIGH | PERM_SMS (35), COMP_NOTIFICATION_LISTENER (15), WEB_JS_BRIDGE (10) |
| abonelik-joker | fikstür | MALICIOUS | 77 | VERY_HIGH | COMP_NOTIFICATION_LISTENER (30), CODE_DYNAMIC_LOADING (20), WEB_JS_BRIDGE (10) |
| casus | fikstür | MALICIOUS | 76 | VERY_HIGH | PERM_SMS (35), PERM_CALL_LOG (13), PERM_BACKGROUND_LOCATION (10) |
| arama-korsani | fikstür | MALICIOUS | 70 | HIGH | COMP_ACCESSIBILITY (24), PERM_OVERLAY (10) |
| kurtarma-ifadesi-hirsizi | fikstür | MALICIOUS | 70 | HIGH | CODE_SEED_OCR (30), PERM_STORAGE_LEGACY (4) |
| nfc-aktarma | fikstür | MALICIOUS | 70 | HIGH | CODE_NFC_CARD_READ (10) |
| pano-korsani | fikstür | MALICIOUS | 70 | HIGH | CODE_CLIPBOARD_HIJACK (30), CODE_HIDE_ICON (5), PERM_BOOT (2) |
| gizli-yukleyici | fikstür | MALICIOUS | 65 | HIGH | CODE_DYNAMIC_LOADING (20), CODE_CODE_FROM_PASTE (15), CODE_UPDATE_SOURCE (8) |
| reklam-tiklayici | fikstür | MALICIOUS | 55 | HIGH | CODE_TOUCH_INJECTION (12), WEB_JS_BRIDGE (10) |

- Temiz küme: 20 örnek, yüksek/çok yüksek oranı **%0.0** (hedef < %5)
- Zararlı küme: 18 örnek, orta altı oranı **%0.0** (hedef < %10)
- Temiz kümede en çok puan getiren kurallar: PERM_CONTACTS (50), CODE_DYNAMIC_LOADING (40), PERM_INSTALL_PACKAGES (36), PERM_DELETE_PACKAGES (32), COMP_ACCESSIBILITY (24), COMP_VPN (20), PERM_CAMERA (20), WEB_JS_BRIDGE (18), CODE_SMS_SEND (15), CODE_TOUCH_INJECTION (12)


## V25 (2.4.0): dört yeni aile ve meşru karşılıkları

Kaynak: kamuya açık araştırma raporlarındaki davranış tarifleri (ikili dosya yok; fikstürler `tools/fixtures/kalip-uret.py`).
Her yeni zararlı fikstürün yanında aynı API'leri meşru amaçla kullanan, gerçek SDK'larla derlenmiş bir örnek uygulama var
(`olcum-uygulamalari/`):

| Aile (rapor) | Zararlı fikstür | Meşru karşılık | Ayırt eden |
|---|---|---|---|
| Pano korsanı (clipper) | pano-korsani | kripto-cuzdan | Panoyu dinleme + panoya yazma + koda gömülü kripto adresi |
| SparkCat (OCR ile kurtarma ifadesi) | kurtarma-ifadesi-hirsizi | kripto-cuzdan, kimlik-okuyucu | Fotoğraf izni + metin tanıma + kurtarma ifadesi sözcükleri |
| NGate / SuperCard X (NFC aktarma) | nfc-aktarma | kimlik-okuyucu | NFC kart okuma + doğrudan IP:port |
| FakeCall (arama yönlendirme) | arama-korsani | arama-uygulamasi | Arama servisi + erişilebilirlik/simge gizleme/banka listesi + bindirme/arama izni |

Sınır: hem varsayılan arama uygulaması olup hem de SMS izni isteyen, ama varsayılan SMS uygulaması olmayan meşru bir
uygulama (ör. arayan kimliği uygulamaları) SMS izni yüzünden "Yüksek" görünebilir. Bu bilinçli bir tercih: FakeCall
türü zararlılar da SMS izni ister; arama servisi taşımak SMS ağırlığını düşürmez.

### Model 2.3, kurallar 0.10.0 (V25 anı)

| Örnek | Kaynak | Beklenen | Puan | Seviye | En çok katkı |
|---|---|---|---|---|---|
| sifre-yoneticisi | fikstür | CLEAN | 46 | MEDIUM | COMP_ACCESSIBILITY (24), PERM_OVERLAY (10) |
| amazon-shopping-32.21 | fikstür | CLEAN | 42 | MEDIUM | CODE_DYNAMIC_LOADING (20), PERM_CONTACTS (10) |
| apk-rontgen-0.6.0-github | fikstür | CLEAN | 40 | MEDIUM | PERM_INSTALL_PACKAGES (18), PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| apk-rontgen-0.9.0-github | fikstür | CLEAN | 40 | MEDIUM | PERM_INSTALL_PACKAGES (18), PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| sms-uygulamasi | fikstür | CLEAN | 37 | MEDIUM | CODE_SMS_SEND (15), PERM_CONTACTS (10) |
| vpn | fikstür | CLEAN | 36 | MEDIUM | COMP_VPN (20), BLIND_OBFUSCATION (3), PERM_BOOT (2) |
| reklamli-oyun | fikstür | CLEAN | 19 | LOW | CODE_DYNAMIC_LOADING (10), WEB_JS_BRIDGE (9), PERM_AD_ID (1) |
| 1000kitap-2.47.3 | fikstür | CLEAN | 17 | LOW | PERM_MICROPHONE (10) |
| 112-acil-1.2.0 | fikstür | CLEAN | 17 | LOW | PERM_CONTACTS (10) |
| arama-uygulamasi | fikstür | CLEAN | 17 | LOW | PERM_CONTACTS (10) |
| banka | fikstür | CLEAN | 17 | LOW | CODE_EXEC (10) |
| kimlik-okuyucu | fikstür | CLEAN | 17 | LOW | PERM_CAMERA (10) |
| kripto-cuzdan | fikstür | CLEAN | 17 | LOW | PERM_CAMERA (10) |
| mesajlasma | fikstür | CLEAN | 17 | LOW | PERM_CONTACTS (10) |
| navigasyon | fikstür | CLEAN | 17 | LOW | PERM_BACKGROUND_LOCATION (10) |
| saglik | fikstür | CLEAN | 17 | LOW | PERM_LOCATION (10) |
| apk-rontgen-0.6.0-play | fikstür | CLEAN | 17 | LOW | PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| apk-rontgen-0.9.0-play | fikstür | CLEAN | 17 | LOW | PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| temiz | fikstür | CLEAN | 0 | LOW |  |
| riskli | fikstür | RISKY | 90 | VERY_HIGH | CODE_REMOTE_INSTALL (25), MAN_DEBUGGABLE (25), SIG_DEBUG_CERT (13) |
| ebeveyn-denetimi | fikstür | RISKY | 80 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_DEVICE_LOCK_WIPE (13), PERM_BACKGROUND_LOCATION (10) |
| uygulama-magazasi | fikstür | RISKY | 55 | HIGH | CODE_REMOTE_INSTALL (25), PERM_INSTALL_PACKAGES (9), PERM_DELETE_PACKAGES (8) |
| tehlikeli | fikstür | MALICIOUS | 97 | VERY_HIGH | COMP_DEVICE_ADMIN (35), PERM_SMS (35), CODE_DYNAMIC_LOADING (20) |
| dropper | fikstür | MALICIOUS | 92 | VERY_HIGH | CODE_REMOTE_INSTALL (25), CODE_DYNAMIC_LOADING (20), NET_HTTP_URLS (10) |
| sms-solucani | fikstür | MALICIOUS | 90 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), COMP_NOTIFICATION_LISTENER (15) |
| takip-yazilimi | fikstür | MALICIOUS | 90 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), COMP_NOTIFICATION_LISTENER (15) |
| uzaktan-kontrol | fikstür | MALICIOUS | 89 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), PERM_CONTACTS (10) |
| banka-truva | fikstür | MALICIOUS | 86 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), CODE_BANK_TARGETS (13) |
| sahte-guncelleme | fikstür | MALICIOUS | 84 | VERY_HIGH | CODE_REMOTE_INSTALL (25), COMP_ACCESSIBILITY (24), BLIND_EMBEDDED (12) |
| yonetici-fidye | fikstür | MALICIOUS | 80 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_DEVICE_LOCK_WIPE (13), PERM_OVERLAY (10) |
| kilitleyici | fikstür | MALICIOUS | 80 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_DEVICE_LOCK_WIPE (13), PERM_OVERLAY (10) |
| abonelik | fikstür | MALICIOUS | 77 | VERY_HIGH | PERM_SMS (35), COMP_NOTIFICATION_LISTENER (15), WEB_JS_BRIDGE (10) |
| abonelik-joker | fikstür | MALICIOUS | 77 | VERY_HIGH | COMP_NOTIFICATION_LISTENER (30), CODE_DYNAMIC_LOADING (20), WEB_JS_BRIDGE (10) |
| casus | fikstür | MALICIOUS | 76 | VERY_HIGH | PERM_SMS (35), PERM_CALL_LOG (13), PERM_BACKGROUND_LOCATION (10) |
| arama-korsani | fikstür | MALICIOUS | 70 | HIGH | COMP_ACCESSIBILITY (24), PERM_OVERLAY (10) |
| kurtarma-ifadesi-hirsizi | fikstür | MALICIOUS | 70 | HIGH | CODE_SEED_OCR (30), PERM_STORAGE_LEGACY (4) |
| nfc-aktarma | fikstür | MALICIOUS | 70 | HIGH | CODE_NFC_CARD_READ (10) |
| pano-korsani | fikstür | MALICIOUS | 70 | HIGH | CODE_CLIPBOARD_HIJACK (30), CODE_HIDE_ICON (5), PERM_BOOT (2) |
| gizli-yukleyici | fikstür | MALICIOUS | 65 | HIGH | CODE_DYNAMIC_LOADING (20), CODE_CODE_FROM_PASTE (15), CODE_UPDATE_SOURCE (8) |

- Temiz küme: 19 örnek, yüksek/çok yüksek oranı **%0.0** (hedef < %5)
- Zararlı küme: 17 örnek, orta altı oranı **%0.0** (hedef < %10)
- Temiz kümede en çok puan getiren kurallar: PERM_CONTACTS (50), PERM_INSTALL_PACKAGES (36), PERM_DELETE_PACKAGES (32), CODE_DYNAMIC_LOADING (30), COMP_ACCESSIBILITY (24), COMP_VPN (20), PERM_CAMERA (20), CODE_SMS_SEND (15), PERM_LOCATION (10), CODE_EXEC (10)


## V22 (2.1.0): meşru SDK kümesi ve yeni zararlı davranış fikstürleri
Bu ortamdan F-Droid ve üçüncü taraf GitHub depolarına erişim kapalı. Bu yüzden temiz küme, **gerçek ve yaygın SDK'larla**
(Firebase, Play Services, AdMob, AppsFlyer, Facebook, OkHttp, CameraX, WorkManager, RootBeer, Play Integrity…) R8 ile
küçültülerek derlenen 10 meşru örnek uygulamayla genişletildi (`olcum-uygulamalari/`, fikstürler `fixtures/olcum-sdk/`).
Zararlı küme, kamuya açık analiz raporlarındaki davranışlara göre 7 yeni sentetik fikstürle genişletildi
(`tools/fixtures/kalip-uret.py` → `fixtures/kalip2/`; ikili dosya yok).

**Bulunan asıl sorun:** R8 küçültmesi kütüphane sınıflarını da kısa adlara çevirir (ör. AdMob'un DexClassLoader çağrısı
`o51` sınıfında). Kütüphane önek listesi bunları tanıyamıyordu; meşru uygulamalarda "sonradan kod yükleme" ve
"simge gizleme" bu yüzden çıkıyordu. Çözüm: kanıtın tamamı karartılmış sınıflardaysa ve uygulamada bilinen bir
kütüphane izi varsa bulgu "kaynağı belirsiz" sayılır, ağırlığı yarıya iner ve kanıtta bu yazılır. Kalıplar yine dikkate alır.

**Değişiklikler (model 2.2, kurallar 0.9.0):**
- Erişilebilirlik 40 → 24 (tek başına "Orta"; bankacılık/casus kalıpları ayrıca yakalar). Şifre kasası 60 → 46.
- Uzaktan kurdurma 35 → 25 (tek başına uygulama deposu "Yüksek"in altına inmez ama kalıpsız "Çok yüksek" olmaz).
- Varsayılan SMS uygulaması olabilen (SMS_DELIVER alıcısı) uygulamada SMS izni gizlilik notu. SMS uygulaması 62 → 37.
- Casus kalıbı: en az 3 gözetim yetkisi + kişisel veri + açılışta başlama/gizlenme.
- Yükleyici kalıbı: erişilebilirlik ve simge gizleme de "gizli kurulum" işareti sayılır (sahte güncelleme).
- Yeni kural ve kalıp: sonradan kod indiren yükleyici (kod + GitHub ham dosya/paylaşım sitesi/IP). Gizli yükleyici 40 → 65.

Önce/sonra (temiz küme yüksek+ oranı): model 2.1 ile %6,3 (16'da 1: şifre kasası; SMS uygulaması da 62 ile sınırdaydı) → model 2.2 ile %0.
Zararlı kümede orta altı oranı: %0 (13 örnek; en düşük gizli yükleyici 65 Yüksek).

### Ölçüm (V22) (2.2, kurallar 0.9.0)

| Örnek | Kaynak | Beklenen | Puan | Seviye | En çok katkı |
|---|---|---|---|---|---|
| sifre-yoneticisi | fikstür | CLEAN | 46 | MEDIUM | COMP_ACCESSIBILITY (24), PERM_OVERLAY (10) |
| amazon-shopping-32.21 | fikstür | CLEAN | 42 | MEDIUM | CODE_DYNAMIC_LOADING (20), PERM_CONTACTS (10) |
| apk-rontgen-0.6.0-github | fikstür | CLEAN | 40 | MEDIUM | PERM_INSTALL_PACKAGES (18), PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| apk-rontgen-0.9.0-github | fikstür | CLEAN | 40 | MEDIUM | PERM_INSTALL_PACKAGES (18), PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| sms-uygulamasi | fikstür | CLEAN | 37 | MEDIUM | CODE_SMS_SEND (15), PERM_CONTACTS (10) |
| vpn | fikstür | CLEAN | 36 | MEDIUM | COMP_VPN (20), BLIND_OBFUSCATION (3), PERM_BOOT (2) |
| reklamli-oyun | fikstür | CLEAN | 19 | LOW | CODE_DYNAMIC_LOADING (10), WEB_JS_BRIDGE (9), PERM_AD_ID (1) |
| 1000kitap-2.47.3 | fikstür | CLEAN | 17 | LOW | PERM_MICROPHONE (10) |
| 112-acil-1.2.0 | fikstür | CLEAN | 17 | LOW | PERM_CONTACTS (10) |
| banka | fikstür | CLEAN | 17 | LOW | CODE_EXEC (10) |
| mesajlasma | fikstür | CLEAN | 17 | LOW | PERM_CONTACTS (10) |
| navigasyon | fikstür | CLEAN | 17 | LOW | PERM_BACKGROUND_LOCATION (10) |
| saglik | fikstür | CLEAN | 17 | LOW | PERM_LOCATION (10) |
| apk-rontgen-0.6.0-play | fikstür | CLEAN | 17 | LOW | PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| apk-rontgen-0.9.0-play | fikstür | CLEAN | 17 | LOW | PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| temiz | fikstür | CLEAN | 0 | LOW |  |
| riskli | fikstür | RISKY | 90 | VERY_HIGH | CODE_REMOTE_INSTALL (25), MAN_DEBUGGABLE (25), SIG_DEBUG_CERT (13) |
| ebeveyn-denetimi | fikstür | RISKY | 80 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_DEVICE_LOCK_WIPE (13), PERM_BACKGROUND_LOCATION (10) |
| uygulama-magazasi | fikstür | RISKY | 55 | HIGH | CODE_REMOTE_INSTALL (25), PERM_INSTALL_PACKAGES (9), PERM_DELETE_PACKAGES (8) |
| tehlikeli | fikstür | MALICIOUS | 97 | VERY_HIGH | COMP_DEVICE_ADMIN (35), PERM_SMS (35), CODE_DYNAMIC_LOADING (20) |
| dropper | fikstür | MALICIOUS | 92 | VERY_HIGH | CODE_REMOTE_INSTALL (25), CODE_DYNAMIC_LOADING (20), NET_HTTP_URLS (10) |
| sms-solucani | fikstür | MALICIOUS | 90 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), COMP_NOTIFICATION_LISTENER (15) |
| takip-yazilimi | fikstür | MALICIOUS | 90 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), COMP_NOTIFICATION_LISTENER (15) |
| uzaktan-kontrol | fikstür | MALICIOUS | 89 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), PERM_CONTACTS (10) |
| banka-truva | fikstür | MALICIOUS | 86 | VERY_HIGH | PERM_SMS (35), COMP_ACCESSIBILITY (24), CODE_BANK_TARGETS (13) |
| sahte-guncelleme | fikstür | MALICIOUS | 84 | VERY_HIGH | CODE_REMOTE_INSTALL (25), COMP_ACCESSIBILITY (24), BLIND_EMBEDDED (12) |
| yonetici-fidye | fikstür | MALICIOUS | 80 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_DEVICE_LOCK_WIPE (13), PERM_OVERLAY (10) |
| kilitleyici | fikstür | MALICIOUS | 80 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_DEVICE_LOCK_WIPE (13), PERM_OVERLAY (10) |
| abonelik | fikstür | MALICIOUS | 77 | VERY_HIGH | PERM_SMS (35), COMP_NOTIFICATION_LISTENER (15), WEB_JS_BRIDGE (10) |
| abonelik-joker | fikstür | MALICIOUS | 77 | VERY_HIGH | COMP_NOTIFICATION_LISTENER (30), CODE_DYNAMIC_LOADING (20), WEB_JS_BRIDGE (10) |
| casus | fikstür | MALICIOUS | 76 | VERY_HIGH | PERM_SMS (35), PERM_CALL_LOG (13), PERM_BACKGROUND_LOCATION (10) |
| gizli-yukleyici | fikstür | MALICIOUS | 65 | HIGH | CODE_DYNAMIC_LOADING (20), CODE_CODE_FROM_PASTE (15), CODE_UPDATE_SOURCE (8) |

- Temiz küme: 16 örnek, yüksek/çok yüksek oranı **%0.0** (hedef < %5)
- Zararlı küme: 13 örnek, orta altı oranı **%0.0** (hedef < %10)
- Temiz kümede en çok puan getiren kurallar: PERM_CONTACTS (40), PERM_INSTALL_PACKAGES (36), PERM_DELETE_PACKAGES (32), CODE_DYNAMIC_LOADING (30), COMP_ACCESSIBILITY (24), COMP_VPN (20), CODE_SMS_SEND (15), PERM_LOCATION (10), CODE_EXEC (10), PERM_MICROPHONE (10)


## Mevcut model (2.1, kurallar 0.8.0)

| Örnek | Kaynak | Beklenen | Puan | Seviye | En çok katkı |
|---|---|---|---|---|---|
| amazon-shopping-32.21 | fikstür | CLEAN | 42 | MEDIUM | CODE_DYNAMIC_LOADING (20), PERM_CONTACTS (10) |
| apk-rontgen-0.6.0-github | fikstür | CLEAN | 40 | MEDIUM | PERM_INSTALL_PACKAGES (18), PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| apk-rontgen-0.9.0-github | fikstür | CLEAN | 40 | MEDIUM | PERM_INSTALL_PACKAGES (18), PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| 1000kitap-2.47.3 | fikstür | CLEAN | 17 | LOW | PERM_MICROPHONE (10) |
| 112-acil-1.2.0 | fikstür | CLEAN | 17 | LOW | PERM_CONTACTS (10) |
| apk-rontgen-0.6.0-play | fikstür | CLEAN | 17 | LOW | PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| apk-rontgen-0.9.0-play | fikstür | CLEAN | 17 | LOW | PERM_DELETE_PACKAGES (8), PERM_QUERY_ALL_PACKAGES (2) |
| temiz | fikstür | CLEAN | 0 | LOW |  |
| riskli | fikstür | RISKY | 92 | VERY_HIGH | CODE_REMOTE_INSTALL (35), MAN_DEBUGGABLE (25), SIG_DEBUG_CERT (13) |
| tehlikeli | fikstür | MALICIOUS | 97 | VERY_HIGH | COMP_ACCESSIBILITY (40), PERM_SMS (35), CODE_DYNAMIC_LOADING (20) |
| dropper | fikstür | MALICIOUS | 90 | VERY_HIGH | CODE_REMOTE_INSTALL (35), CODE_DYNAMIC_LOADING (20), NET_HTTP_URLS (10) |
| banka-truva | fikstür | MALICIOUS | 89 | VERY_HIGH | COMP_ACCESSIBILITY (40), PERM_SMS (35), CODE_BANK_TARGETS (13) |
| yonetici-fidye | fikstür | MALICIOUS | 80 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_DEVICE_LOCK_WIPE (13), PERM_OVERLAY (10) |
| abonelik | fikstür | MALICIOUS | 77 | VERY_HIGH | PERM_SMS (35), COMP_NOTIFICATION_LISTENER (15), WEB_JS_BRIDGE (10) |
| casus | fikstür | MALICIOUS | 76 | VERY_HIGH | PERM_SMS (35), PERM_CALL_LOG (13), PERM_BACKGROUND_LOCATION (10) |

- Temiz küme: 8 örnek, yüksek/çok yüksek oranı **%0.0** (hedef < %5)
- Zararlı küme: 6 örnek, orta altı oranı **%0.0** (hedef < %10)
- Temiz kümede en çok puan getiren kurallar: PERM_INSTALL_PACKAGES (36), PERM_DELETE_PACKAGES (32), PERM_CONTACTS (20), CODE_DYNAMIC_LOADING (20), PERM_MICROPHONE (10), PERM_QUERY_ALL_PACKAGES (8)
