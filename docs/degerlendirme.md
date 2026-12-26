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


### İkinci küme sonucu (tek ölçüm, kurallar değiştirilmeden, 2026-12-26)
**Yüksek+ (yanlış alarm): 15/20 = %75. Eşik (%5) açık farkla aşıldı.** Bu, kuralların daha önce hiç görmediği, gerçek
imzalı ve yaygın kullanılan uygulamalardaki ilk sonuçtur; olduğu gibi yazıldı, hiçbir kural değiştirilmedi.

| Uygulama | Puan | Seviye | En çok katkı |
|---|---|---|---|
| prebuiltgmscore | 99 | VERY_HIGH | COMP_DEVICE_ADMIN (35), PERM_SMS (35), CODE_DYNAMIC_LOADING (20) |
| prebuiltgmail | 97 | VERY_HIGH | COMP_DEVICE_ADMIN (35), CODE_REMOTE_INSTALL (25), CODE_SCREEN_CAPTURE (15) |
| velvet | 93 | VERY_HIGH | PERM_SMS (35), CODE_CLIPBOARD_HIJACK (15), PERM_BACKGROUND_LOCATION (10) |
| phonesky | 87 | VERY_HIGH | PERM_SMS (35), CODE_DYNAMIC_LOADING (20), PERM_CONTACTS (10) |
| prebuiltbugle | 83 | VERY_HIGH | PERM_CALL_LOG (25), CODE_DYNAMIC_LOADING (20), PERM_CONTACTS (10) |
| drive | 82 | VERY_HIGH | CODE_REMOTE_INSTALL (25), PERM_CONTACTS (10), PERM_INSTALL_PACKAGES (9) |
| googledialer | 78 | VERY_HIGH | PERM_SMS (35), PERM_CONTACTS (10), CODE_DYNAMIC_LOADING (10) |
| talkback | 71 | HIGH | COMP_ACCESSIBILITY (24), CODE_SCREEN_CAPTURE (15), PERM_MICROPHONE (10) |
| latinimegoogleprebuilt | 70 | HIGH | CODE_CLIPBOARD_HIJACK (30), PERM_CONTACTS (10), CODE_DYNAMIC_LOADING (10) |
| youtube | 60 | HIGH | CODE_SCREEN_CAPTURE (15), PERM_CONTACTS (10), CODE_DYNAMIC_LOADING (10) |
| maps | 56 | HIGH | CODE_DYNAMIC_LOADING (20), PERM_BACKGROUND_LOCATION (10) |
| photos | 56 | HIGH | CODE_DYNAMIC_LOADING (20), PERM_CONTACTS (10) |
| youtubemusicprebuilt | 55 | HIGH | PERM_CONTACTS (10), CODE_DYNAMIC_LOADING (10) |
| googlecontacts | 52 | HIGH | COMP_NOTIFICATION_LISTENER (30), PERM_CONTACTS (10) |
| nexuslauncherrelease | 52 | HIGH | COMP_NOTIFICATION_LISTENER (30), CODE_TOUCH_INJECTION (10) |
| calendargoogleprebuilt | 17 | LOW | PERM_CONTACTS (10) |
| googletts | 17 | LOW | PERM_MICROPHONE (10) |
| prebuiltdeskclockgoogle | 17 | LOW | CODE_ROOT_SEARCH (10) |
| wellbeingprebuilt | 17 | LOW | PERM_BACKGROUND_LOCATION (10) |
| markupgoogle-v2 | 10 | LOW | MAN_ALLOW_BACKUP (4), CODE_HIDE_ICON (2), BLIND_NATIVE (1) |

Gözlenen nedenler (düzeltme yapılmadı; düzeltilirse bu küme de görülmüş sayılır):
- Kümede en çok puan getiren kurallar: PERM_SMS (140), CODE_DYNAMIC_LOADING (140), PERM_CONTACTS (110),
  COMP_NOTIFICATION_LISTENER (75), COMP_DEVICE_ADMIN (70), CODE_REMOTE_INSTALL (50), CODE_SCREEN_CAPTURE (45),
  CODE_CLIPBOARD_HIJACK (45), PERM_BACKGROUND_LOCATION (40).
- Büyük, çok özellikli uygulamalar (Play Hizmetleri, Gmail, Google uygulaması, Play Store) zararlıların kullandığı
  yetkilerin çoğunu meşru olarak taşıyor: kurumsal e-posta için cihaz yöneticisi, uygulama güncelleme, dinamik modül yükleme.
- V25'te eklenen pano korsanı kuralının kripto adres deseni hatalı: 32 haneli onaltılık dizgiler ve
  "ThirdPartyDeviceManagementRequired" gibi sözcükler adres sanılıyor; Gboard ve Google uygulaması bu yüzden puan aldı.
- Kurallar tek tek uygulamanın ne yaptığına değil, hangi yetkiyi taşıdığına bakıyor; bu tür uygulamalarda ayırt edici değil.

Sonuç: mevcut kural kümesi, kalıp örnekleri ve AOSP kümesinde iyi görünse de, gerçek büyük uygulamalarda temizi
zararlıdan ayırmıyor. Zararlı tarafın gerçek ölçümü de yok. Bu iki eksik kapanmadan "zararlıyı ayırıyor" denemez.

## V30 (2.9.0): puanlamanın yeniden kurulması
İkinci küme sonucundan sonra puanlama ilkesi değişti (model 3.0, kurallar 0.13.0):
- **Kanıt kapısı:** hiçbir zararlı davranış kalıbı eşleşmezse puan en çok 49 (Orta). İzinler, yetkiler ve yaygın kod
  özellikleri toplanarak "Yüksek" üretmez; hepsi raporda bulgu olarak görünmeye devam eder. Tek bir ağır bulgunun puanı
  50'ye çektiği alt sınır kaldırıldı. İmzası bozuk dosya alt sınırı (bütünlük kanıtı) kaldı.
- **Kötü niyet işareti:** kalıplar artık temiz geliştirme kümelerinde (58 uygulama) neredeyse hiç görülmeyen bir işaret
  ister: koda gömülü IP:port komuta adresi, banka/cüzdan hedef listesi (en az 3), kod paylaşım sitesinden kod indirme,
  dışarıdan güncelleme kaynağı, doğrulanmış kripto adresi ile pano izleme, fotoğraflarda kurtarma ifadesi taraması.
  Dropper kalıbında gömülü paket de sayılır.
- **Hata düzeltmeleri:** kripto adresleri artık Base58Check/bech32 sağlamasıyla doğrulanıyor; kod paylaşım kuralı
  geri döngü ve yerel ağ adreslerini (127.x, 10.x, 192.168.x) indirme kaynağı saymıyor.
- Uygulama veya paket adına göre muafiyet yok; kurulum kaynağı ve yayıncı imzası puanı düşürmüyor (yayıncı imzası kullanılmadı).

Geliştirme kümeleri (artık görülmüş; ayrık sonuç değildir):

| Küme | Önce (2.8.0) | Sonra (2.9.0) |
|---|---|---|
| Google imzalı 20 uygulama, Yüksek+ | 15/20 (%75) | 0/20 (%0) |
| AOSP 24 uygulama, ham (genel test anahtarıyla) | 21/24 (%87,5) | 0/24 (%0) |
| AOSP 24 uygulama, imza nötr | 1/24 (%4,2) | 0/24 (%0) |
| Gerçek SDK'lı 14 örnek uygulama | 0/14 | 0/14 |
| Yazar zararlı fikstürleri, Yüksek+ (yakalama) | 18/18 (%100) | **8/18 (%44)** |
| Yazar zararlı fikstürleri, Orta altı (kaçırma) | 0/18 | 1/18 (%5,6) |

**Yakalama düştü ve bu gizlenmiyor.** Yüksek'ten Orta'ya düşen fikstürler ve nedeni (hepsinde kötü niyet işareti yok,
yalnızca yetki ve yaygın kod özelliği birleşimi var): abonelik dolandırıcılığı (2), casus ve takip yazılımı (2),
cihaz yöneticisi fidye/kilitleyici (2), SMS solucanı, arama korsanı, çok yetkili sentetik örnek. Reklam tıklayıcı Düşük'e
indi (17). Bu tür zararlılar gerçekte komuta adresini çoğu zaman şifreli ya da alan adıyla taşır; statik analiz bu durumda
onları büyük meşru uygulamalardan güvenilir biçimde ayıramıyor. Tasarım bilinçli olarak yanlış alarmı azaltmayı seçti;
bedeli bu tür zararlıların "Orta"da kalması. Liste ve nedenler `rules/src/test/.../V30Beklenti.kt` içinde test olarak tutuluyor.

## Üçüncü ayrık temiz küme (ölçümden önce yazıldı, 2026-12-26; model 3.0, commit 6e88f68)
Google dışı yayıncılar arandı. Bu ortamda izin verilen kaynaklar: Android SDK (Google), PyPI ve npm. F-Droid ve başka
depoların GitHub sürüm sayfaları kapalı. PyPI ve npm paketlerinin içinde dağıtılan gerçek, imzalı APK'lar:

| Uygulama | Paket adı | Yayıncı | Kaynak paket |
|---|---|---|---|
| ATX (uiautomator2 aracı) | com.github.uiautomator2 | openatx (Xiaocong He) | PyPI `uiautomator2` 3.15.4 |
| Appium Settings | io.appium.settings | Appium (OpenJS Vakfı) | npm `io.appium.settings` 9.2.32 |
| Appium UiAutomator2 Server | io.appium.uiautomator2.server | Appium | npm `appium-uiautomator2-server` 11.10.0 |
| Yosemite (Airtest) | com.netease.nie.yosemite | NetEase | PyPI `airtest` 1.4.3 |

Sayı: 4. Bu küme %5 eşiğini sınamak için çok küçük (tek yanlış alarm %25 eder); sonuç bilgi amaçlıdır, geçme/kalma
kararı verilmez. Hepsi test otomasyon araçları (erişilebilirlik, giriş yöntemi, bildirim dinleyici, sahte konum gibi
güçlü yetkiler kullanır); zor ama meşru örneklerdir. İkisi hata ayıklama veya genel test anahtarıyla imzalı; imza
nötrlenmez. Kurallar değiştirilmeden bir kez ölçülür, ilk sonuç olduğu gibi yazılır.

### Üçüncü küme sonucu (tek ölçüm, kurallar değiştirilmeden)
**Yüksek+: 0/4.** Dördü de Orta: Airtest Yosemite 49, Appium Settings 49, Appium UiAutomator2 Server 49, ATX 47.
Üçünde puan kanıt kapısında (49) durdu: SMS okuma, erişilebilirlik, hata ayıklanabilir derleme ve genel test anahtarı
gibi bulgular var ama kötü niyet işareti yok. Yani bu araçlar "Yüksek" değil, ama "Orta" ile kullanıcıya dikkat diye
gösteriliyor. Örnek sayısı (4) eşik kararı için yetersiz; Google dışı daha büyük bir gerçek küme bu ortamdan bulunamadı.

## V31 (2.10.0): düşen on örnek tek tek
V30'da "Yüksek"in altına düşen on yazar fikstürü tek tek incelendi. Soru: elimizdeki olgularda meşru uygulamadan
ayıran bir davranış birleşimi var mı? Kural: 49 kanıt sınırı gevşetilmedi, izinler yeniden toplanmadı, `kalip`
fikstürleri değiştirilmedi, yeni zararlı örnek yazılmadı.

**Çıkarıcı genişletildi.** Eski olgularda her API için en çok 5 çağıran sınıf tutuluyordu; büyük uygulamalarda "aynı
sınıfta" sorusu cevapsız kalıyordu. Artık davranış API'leri (SMS gönderme, operatör okuma, kilitleme, şifre
değiştirme, sahte dokunma, komut çalıştırma, dış kod yükleme vb.) sınıf başına sınırsız tutuluyor (`behaviourClasses`).
Yeni olgular: rehber sağlayıcısına erişim (`ContactsContract` statik alanları veya `content://com.android.contacts`) ve
su dosya yolu. Temiz kümeler (Google 20, AOSP 24, üçüncü küme 4) aynı APK'lerden yeni çıkarıcıyla yeniden çıkarıldı;
Google kümesinde ayrıca V30 kripto adresi düzeltmesinin elediği yanlış "dikkat çekici string"ler de düştü. Sentetik üç
fikstür, değişmeyen test APK'lerinden yeniden türetildi (yalnızca yeni alan eklendi; sonuçları önceki olgularla aynı).

| Örnek | Sonuç | Kanıt veya neden |
|---|---|---|
| abonelik | **yakalanıyor** (Abonelik kalıbı) | Aynı sınıf SIM operatörünü okuyup SMS gönderiyor (`CODE_SMS_BY_OPERATOR`; varsayılan SMS uygulamasında sayılmaz) |
| yonetici-fidye | **yakalanıyor** (Yönetici kötüye kullanımı) | Aynı sınıf ekranı kilitliyor ve ekran şifresini değiştiriyor (`CODE_ADMIN_LOCK_RESET`) |
| kilitleyici | **yakalanıyor** (Yönetici kötüye kullanımı) | Aynı birleşim |
| reklam-tiklayici | **yakalanıyor** (Reklam dolandırıcılığı) | Aynı sınıf web sayfası açıp ona program içinde üretilmiş dokunma gönderiyor (`CODE_WEBVIEW_TOUCH`) |
| arama-korsani | **yakalanıyor** (Arama korsanı) | Arama ekranı servisi var ama numara çevirme ekranı yok (telefon uygulaması değil) ve erişilebilirlik servisi var (`COMP_INCALL_NOT_DIALER`) |
| sentetik/tehlikeli | **yakalanıyor** (yeni: Root yükleyici) | Aynı sınıf su yolunu kullanıp komut çalıştırıyor ve dış kod yüklüyor (`CODE_ROOT_DEX_LOADER`) |
| sms-solucani | yakalanamıyor | Rehberden SMS'e aynı kod yolu fikstürde yok. Çıkarıcı artık rehber erişimini topluyor ve kural yazıldı (`CODE_CONTACTS_TO_SMS`, SMS solucanı kalıbı); eski fikstür bu olguyu taşımadığı için sayılmıyor |
| casus | yakalanamıyor | İzinler + bileşen kapatma + ses kaydı; Google uygulaması (Velvet) aynı birleşimi taşıyor. Başlatıcı simgesini gizleme olgusu denendi (bileşen kapatan sınıf başlatıcı ekranı anıyor mu): temiz 48 uygulamanın 9'unda da var, ayırt etmiyor, bırakıldı |
| takip-yazilimi | yakalanamıyor | Aynı durum; davranışlar ayrı sınıflarda |
| abonelik-joker | yakalanamıyor | Operatör okuma, web köprüsü, dinamik kod ve bildirim dinleyici ayrı sınıflarda; aynı dört özellik GmsCore ve Google uygulamasında da var. Gereken olgu: web köprüsüne açılan metot adları (`@JavascriptInterface`) veya operatör kodunun adrese aktığı kod yolu; bu sürümde çıkarılmadı |

Her değişiklikten sonra (görülmüş kümeler; kurallar bu kümelere bakılarak seçildi, bağımsız kanıt değildir):

| Adım | Google Yüksek+ | AOSP Yüksek+ (ham) | Üçüncü küme Yüksek+ | Yazar zararlıları Yüksek+ (18) |
|---|---|---|---|---|
| 0: V30 (yeni çıkarıcıyla) | 0/20 | 0/24 | 0/4 | 8/18 |
| 1: operatöre göre SMS | 0/20 | 0/24 | 0/4 | 9/18 |
| 2: kilitleme + şifre değiştirme | 0/20 | 0/24 | 0/4 | 11/18 |
| 3: web sayfasına sahte dokunma | 0/20 | 0/24 | 0/4 | 12/18 (Orta altı 0) |
| 4: root yükleyici | 0/20 | 0/24 | 0/4 | 13/18 |
| 5: telefon uygulaması olmayan arama ekranı | 0/20 | 0/24 | 0/4 | 14/18 |
| 6: rehberden SMS | 0/20 | 0/24 | 0/4 | 14/18 |

(18 = `kalip` 5 + `kalip2` 12 + sentetik tehlikeli; sentetik riskli ayrıca Yüksek+.) Altı yeni işaretin hiçbiri temiz
geliştirme kümelerinde (Google, AOSP, üçüncü küme, gerçek SDK'lı örnekler, gerçek uygulamalar) tetiklenmiyor; bunu
`AyniSinifTest` denetliyor. Yakalama %80 eşiğine ulaşmadı: 14/18 = %78.

### 49 sınırı temiz sonucu ne kadar tek başına belirliyor
Aynı kurallarla, kanıt kapısı kapalı (puan sınırsız) ölçüm:

| Küme | Sınırla Yüksek+ | Sınırsız Yüksek+ |
|---|---|---|
| Google 20 | 0/20 | 9/20 (%45) |
| AOSP 24 (ham) | 0/24 | 21/24 (%87,5) |
| Üçüncü küme 4 | 0/4 | 3/4 |
| Yazar zararlıları 18 | 14/18 | 18/18 |

Temiz kümelerdeki %0'ı tek başına 49 sınırı belirliyor: hiçbir temiz uygulamada kalıp yok, sınır kalkarsa yanlış alarm
%45–%88'e döner. Yeni kuralların temiz sonuca katkısı yok (temizde hiç tetiklenmiyorlar); katkıları yalnızca yakalama
tarafında. Sınırsız ölçümde 18/18 yakalama, izin toplamının "Yüksek" ürettiği eski davranıştır ve aynı toplam temizleri
de yükseltir.

## Telefon ölçüm dosyası: yöntem (ölçümden önce yazıldı, 2026-12-26; V32 / 2.11.0)
Ekrem'in telefonundaki uygulamalar şimdiye kadar hiç görülmemiş bir kümedir. Dosya geldiğinde aşağıdaki yöntem
değiştirilmeden bir kez uygulanır; sonuç olduğu gibi yazılır ve küme bundan sonra "görülmüş" sayılır.

- **Dosya:** 2.11.0 veya sonrası, Kurulu uygulamalar > Hepsini tara > "Ölçüm için dışa aktar" (`.jsonl.gz`). Her kayıt
  taramanın tüm olgularını taşır; ölçüm bulguları güncel kurallarla olgulardan yeniden üretir. 2.10.0 ve öncesinin
  dosyası olgu taşımaz: o zaman yalnızca cihazdaki bulgu kimlikleri kullanılır ve o sürümde olmayan kurallar
  `:rules:measure` çıktısında "Eksik olgular" başlığıyla adıyla yazılır; mümkünse dosya 2.11.0 ile yeniden alınır.
- **Kurallar:** ölçüm anındaki taslak PR'ın kuralları (şu an 0.14.0, model 3.1). Dosyaya bakıldıktan sonra kural
  değiştirilip yeniden ölçülmez; değişiklik gerekirse sonraki ayrık kümeye kadar bekler.
- **"Temiz" etiketi bir varsayımdır, doğrulanmış bilgi değildir.** Yükleyicisi Play Store (`com.android.vending`) veya
  Galaxy Store olan ya da sistemle gelen uygulamalar temiz varsayılır. Mağazalarda da zararlı uygulama bulunabilir; bu
  yüzden sonuç "Ekrem'in telefonundaki mağaza ve sistem uygulamalarında Yüksek+ oranı" olarak raporlanır, "temiz
  uygulamalarda yanlış alarm oranı" diye kesinleştirilmez. Başka kaynaktan kurulanlar (APK Röntgen dahil) "bilinmiyor"
  sayılır ve oranın dışında kalır; sayıları ayrıca yazılır. Kurulum kaynağı puanı etkilemez (Ekrem'in kuralı); yalnızca
  ölçüm etiketi için kullanılır.
- **Eşik:** temiz varsayılan uygulamalarda Yüksek+ en çok %5. Sistem uygulamaları ve mağaza uygulamaları ayrıca da
  yazılır. Yüksek+ çıkan her uygulama için kalıp ve kanıt (uygulama adı olmadan) yazılır; elle inceleme sonucu ayrı
  sütunda belirtilir ("gerçekten şüpheli" bulunan bir uygulama oranı düzeltmek için etiketten çıkarılmaz, not edilir).
- **Gizlilik:** uygulama adları ve dosyanın kendisi repoya girmez; yalnızca toplam sayılar, kural kimlikleri ve
  kalıplar yazılır. Dosya yalnızca Ekrem paylaşırsa telefondan çıkar; kişisel veri (mesaj, fotoğraf, rehber) içermez.
- **Uçtan uca sınama (V32):** 250 kayıtlık sentetik liste (48 temiz geliştirme uygulamasının olguları) yazıldı, okundu ve
  ölçüldü: dosya 5,0 MB (gzip), yaz + oku + ölç 4,5 sn; yeniden üretilen bulgular cihazdaki raporla birebir aynı; davranış
  sınıfı olguları eksiksiz (`OlcumDosyasiTest`). Önceki oturumdan geri yüklenen ve raporu bellekte olmayan uygulamalar
  dosyaya sessizce eksik girmesin diye dışa aktarma önce onları yeniden tarar.

## V32: kötü niyet kanıtı yokken birleşen izleme yetkileri
Kalıp ve kötü niyet işareti yokken en az 5 izleme yetkisi (SMS okuma veya gönderme, arama geçmişi, rehber, arka
planda konum, mikrofon, kamera, bildirim okuma, erişilebilirlik, ekran kaydı) birleşirse raporun başlığı "Belirgin bir
zararlı belirtisi yok" yerine "Kötü niyet kanıtı bulunmadı; ama izleme yetkileri bir arada" olur ve hangi yetkilerin
birleştiğini sade Türkçe sayar. Puan, seviye ve öneriler değişmez; yalıtma, internet kesme veya izin kapatma önerilmez.
Casus, takip yazılımı ve SMS solucanı fikstürleri bu başlığı alıyor (`RaporDiliTest`). Temiz geliştirme kümelerinde de
alanlar var: Google 2/20, AOSP 0/24, üçüncü küme 2/4 (iki test otomasyon aracı); bu yetkileri gerçekten birlikte
taşıyorlar. Eşik 3 olsaydı Google 10/20, 4 olsaydı 7/20 olurdu; 5 seçildi.

## Dördüncü ayrık temiz küme (ölçümden önce yazıldı, 2026-12-26; kurallar 0.14.0, model 3.1, 2.11.0)
**Seçim ölçütü:** gerçek, imzalı APK; herkese açık bir paket deposunda (PyPI, npm) bilinen açık kaynak projenin kendi
paketinde dağıtılıyor; Google dışı geliştirici; paket adı daha önceki hiçbir kümede (geliştirme, ayrık, sentetik,
yazar fikstürleri) yok; aynı paket adından tek APK. Telif sorunu olan veya kaynağı belirsiz paketler (ör. mağaza
uygulamasının "eski sürüm" kopyası) alınmadı; güvenlik test ajanları (uzaktan kabuk açan) etiket tartışmalı olduğu için
alınmadı. F-Droid, Maven Central araması ve diğer depoların sürüm sayfaları bu ortamda kapalı.

| Uygulama | Paket adı | Geliştirici | Kaynak paket |
|---|---|---|---|
| Poco servisi | com.netease.open.pocoservice | NetEase (Airtest Project) | PyPI `pocoui` 1.0.94 |
| UiAutomator JSON-RPC sunucusu | com.github.uiautomator | xiaocong | PyPI `uiautomator` 1.0.2 |
| Appium Espresso sunucusu | io.appium.espressoserver.test | Appium | npm `appium-espresso-driver` 11.7.3 |
| Appium Unlock | io.appium.unlock | Appium | npm `appium-unlock` 0.1.1 |
| Appium Unicode IME | io.appium.android.ime | Appium | npm `appium-android-ime` 1.0.2 |
| STFService | jp.co.cyberagent.stf | DeviceFarmer (CyberAgent) | npm `@devicefarmer/stfservice-prebuilt` |

Sayı: 6. Hepsi test otomasyon araçları; erişilebilirlik, giriş yöntemi, ekran kilidi, uzaktan komut gibi güçlü
yetkiler taşırlar (zor ama meşru örnekler). Beşi hata ayıklama anahtarıyla imzalı; imza nötrlenmez. Kurallar
değiştirilmeden bir kez ölçülür; ayrıca 49 tavanı olmadan (aynı kurallar, kanıt kapısı kapalı) kaç uygulamanın
"Yüksek" çıkacağı yazılır. Küme %5 eşiğini sınamak için çok küçüktür: 0/6 bile %95 güven aralığında %0–%46 demektir.
Sonuç bilgi amaçlıdır; eşik aşılırsa düzeltme genel davranış düzeyinde yapılır ve küme görülmüş sayılır.

### Dördüncü küme sonucu (tek ölçüm, kurallar değiştirilmeden)
**Yüksek+: 0/6 (%0).** Beşi Orta (49, kanıt kapısında), STFService Düşük (17). Küme küçük: %95 güven aralığı (Clopper–Pearson)
%0–%46; yani bu sonuç %5 eşiğinin tutulduğunu kanıtlamaz, yalnızca çelişmez. Eşik aşılmadığı için kural değişmedi.

**49 tavanı olmasaydı:** aynı kurallarla 5/6 Yüksek+ (%83): Poco servisi 87, Espresso sunucusu 71, Unicode IME 60,
Unlock 60, UiAutomator 58. En çok katkı: hata ayıklanabilir derleme (MAN_DEBUGGABLE), hata ayıklama sertifikası,
dinamik kod yükleme, cihaz yöneticisi. Hiçbirinde zararlı davranış kalıbı yok; "temiz" sonucu yine tamamen tavana dayanıyor.
Bu araçların çoğu hata ayıklama derlemesi olduğu için mağaza uygulamalarını temsil etmez.

## Yeniden çalıştırma
- Ölçüt testi: `./gradlew :rules:test --tests '*AyrikDegerlendirmeTest*'` (imza nötr yanlış alarm ≤ %5).
- Dördüncü küme: `./gradlew :rules:measure --args="fixtures/ayrik/temiz-k4 --labels fixtures/ayrik/temiz-k4/etiketler.json"`.
- Telefon dosyası: `./gradlew :rules:measure --args="<dosya>.jsonl.gz --out sonuc.md"` (eksik olgular varsa çıktıda yazılır).
- Adım adım ve sınırsız ölçüm: `./gradlew :rules:test --tests '*OlcumAdim*' -Dadim=/tmp/adim.txt [-Dmodel=puan-modeli.json]`.
- Üçüncü küme: `./gradlew :rules:measure --args="fixtures/ayrik/temiz-k3 --labels fixtures/ayrik/temiz-k3/etiketler.json"`.
- İkinci küme: `./gradlew :rules:measure --args="fixtures/ayrik/temiz-google --labels fixtures/ayrik/temiz-google/etiketler.json"`.
- Tablo: `./gradlew :rules:measure --args="fixtures/ayrik/temiz-aosp --labels fixtures/ayrik/temiz-aosp/etiketler.json"` (ham).
- Kümenin yeniden üretimi: SDK yöneticisiyle `system-images;android-35;default;x86_64`, `system.img` içindeki `super`
  bölümünden system/system_ext/product ext4 kalıpları, `debugfs rdump`, ardından `:rules:fixture`. APK'lar repoya girmez.
