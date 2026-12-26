# Kararlar

Tarihli kararlar ve gerekçeleri. Lisans/yayın etkili veya geri alınamaz kararlar Ekrem'e sorulur ve onayı burada not edilir.

## 2026-12-20 — Repo ve dallar
- Repo `iwillcodesomething/apk-rontgen` ÖZEL oluşturuldu (görünürlük Ekrem'in kararı).
- main'e yalnızca depo başlangıcı (README, .gitignore) konuldu. Sürümler dal + taslak PR: `v0-iskelet` → main, `v1-...` → `v0-iskelet` (yığın).

## 2026-12-20 — Teknoloji yığını
- AGP 8.13.2, Gradle 8.14.3, Kotlin 2.2.21, Compose BOM 2025.10.01, kotlinx.serialization 1.9.0.
- Gerekçe: bilinen, kararlı kombinasyon. AGP 9.x / Gradle 9.x mevcut ama derleme DSL'i değişti; yükseltme V8'de (arayüz cilası) planlandı.
- Bytecode hedefi Java 17; derleme JDK 21 ile (CI ve yerel).

## 2026-12-20 — Kural dosyalarının yeri
- Tek kaynak: `rules/data/rules/*.json`. `rules` modülü testlerde sınıf yolundan, uygulama `assets/rules/` olarak paketler (`app` → `assets.srcDir("../rules/data")`).
- JSON anahtarları İngilizce (`id, title, description, advice, weight, evidenceType, category, condition`), metinler Türkçe. V8'de `en` metinleri eklenecek.

## 2026-12-20 — Test imzası
- Test APK'leri repodaki `signing/test-imza.p12` ile imzalanır (parola gizli değil, `signing/README.md`).
- Gerekçe: CI ve yerel derlemeler aynı anahtarla imzalanırsa yeni test APK'si eskisinin üstüne kurulur (kaldır-kur gerekmez). GitHub sırlarına (Secrets) bu oturumdan yazma izni yok.
- Sınır: bu anahtar gizli sayılmaz; repo açık yapılırsa herkes görebilir. Yalnızca test sürümleri içindir. (Güncelleme: repo açıldı, aşağıya bakın.)
  Kalıcı yayın (Play) anahtarı repoya asla girmez (V11; yol haritası kaydı öncesi V10). İstenirse Ekrem test anahtarını GitHub Secrets'a taşıyabilir.

## 2026-12-20 — Repo açık yapıldı (Ekrem'in kararı)
- Ekrem repoyu herkese açık yaptı; Actions artık çalışıyor.
- Sabit indirme linki: her sürüm dalına push'ta CI, GitHub Releases'a `test-<sürüm>` etiketiyle test APK'sini koyar.
  - En güncel test APK'si: https://github.com/iwillcodesomething/apk-rontgen/releases/latest/download/apk-rontgen.apk
  - Belirli sürüm: `releases/download/test-<sürüm>/apk-rontgen-<sürüm>-test.apk`
  - "latest" yalnızca en yüksek sürüm numarasını gösterir (eski dal yeniden derlense de geri gitmez).
  - Bu release'ler test sürümüdür; main'e birleştirme anlamına gelmez.

## 2026-12-20 — Test imzası yeniden değerlendirildi (repo açık)
- Durum: `signing/test-imza.p12` ve parolası artık herkese açık. Bu anahtarla imzalanmış, `com.apkrontgen.app` adlı
  sahte bir APK, Ekrem'in telefonundaki test sürümünün üzerine "güncelleme" olarak kurulabilir. Kullanıcının o APK'yi
  bilerek kurması gerektiğinden pratik risk düşük, ama bir güvenlik uygulaması için doğru değil.
- Anahtarı repodan silmek çözüm değil (git geçmişinde kaldı); çözüm anahtarı değiştirmek (rotasyon).
- Hazırlanan altyapı: CI, `APK_RONTGEN_KEYSTORE_B64`, `APK_RONTGEN_KEYSTORE_PASSWORD`, `APK_RONTGEN_KEY_ALIAS` sırları
  tanımlıysa onları kullanır; tanımlı değilse repodaki herkese açık anahtara düşer.
- Ajan GitHub Secrets'a yazamıyor (bu ortamdan izin yok); sırları Ekrem ekleyebilir.
- **Açık karar (Ekrem):** Öneri: yeni gizli test anahtarı üretilsin, Ekrem 3 sırrı GitHub'a eklesin. Geçişte telefondaki
  test uygulaması bir kez kaldırılıp yeniden kurulur (imza değiştiği için). Karar verilene kadar herkese açık anahtar kullanılır.
- Play/kalıcı yayın anahtarı her durumda repoya girmez (V11).

## 2026-12-20 — İnternet izni denetimi
- Manifestte INTERNET ve ACCESS_NETWORK_STATE `tools:node="remove"` ile silinir (bağımlılıklar eklemeye çalışırsa da).
- CI her derlemede `tools/izin-kontrol.sh` ile APK izinlerini denetler; INTERNET / AD_ID görürse başarısız olur.
- Yedekleme kapalı (`allowBackup=false`, data extraction rules her şeyi hariç tutar): tarama geçmişi cihaz dışına çıkmaz.

## 2026-12-20 — Gezinme
- V0'da kütüphanesiz basit ekran durumu (`AppRoot`). Ekran sayısı artarsa Navigation Compose (Apache-2.0) değerlendirilir.

## 2026-12-20 — V1: analiz mimarisi
- APK → çıkarıcılar → `ApkFacts` (saf veri, JSON) → kural motoru → bulgular. Fikstür = `ApkFacts` JSON'u (+ okunabilir manifest XML);
  `./gradlew :core-analysis:extractFixture --args="<apk> <klasör> <ad>"` ile üretilir. İkili APK repoya girmez.
- AXML ve resources.arsc ayrıştırıcıları kendi yazımımız (bağımlılık yok, karartılmış öznitelik adlarına karşı kaynak kimliğiyle okuma).
  Bozuk girdide yalnızca `MalformedDataException` fırlatır (bulanık test: 500 rastgele bozulma).
- İmza: apksig (Apache-2.0). Doğrulanamazsa v1 PKCS#7'den sertifika okunmaya çalışılır.
- Ağ güvenliği yapılandırması manifestteki referanstan, çözülemezse res/ altındaki `network-security-config` kök elemanlı XML'lerden okunur.
- Sentetik test APK'leri (`core-analysis/src/test/resources/apks/`): kodu olmayan, bizim ürettiğimiz zararsız APK'ler
  (`tools/fixtures/olustur.sh`). Bunlar kural 8 kapsamında değildir (zararlı/korsan değil).
- Pulsar TV testi yazıldı (`PulsarTvFixtureTest`); fikstür gelene kadar "atlandı" olarak raporlanır.

## 2026-12-20 — V1: geçici puan ve önem seviyeleri
- Önem: ağırlık ≥40 çok yüksek, ≥25 yüksek, ≥12 orta, ≥4 düşük, altı bilgi.
- Ön puan: `100·(1−e^(−Σağırlık/60))`; seviye bantları 0–19 düşük, 20–49 orta, 50–74 yüksek, 75–100 çok yüksek.
- Gerekçe: V4'e kadar kullanıcıya bir fikir vermek; çok bulgu 100'e yaklaşır ama aşmaz. Ekranda "ön puan" olarak etiketli. V4'te gerekçeli modelle değişecek.
- `allowBackup` yazılmamışsa Android varsayılanı (true) sayılır, kanıtta "varsayılan" diye belirtilir.

## 2026-12-20 — V2: DEX taraması
- dexlib2 (BSD-3) değerlendirildi; Guava bağımlılığıyla APK'ye birkaç MB ekliyor. İhtiyacımız yalnızca string/tür/metot tabloları ve
  invoke-*/const-string hedefleri olduğu için kendi asgari DEX okuyucumuzu yazdık (bağımlılık ve lisans yükü yok).
- Bayt kodu yürütülerek "hangi sınıf hangi API'yi çağırıyor / hangi adresi kullanıyor" çıkarılır. Bu sayede bilinen kütüphanelerden
  gelen çağrılar (ör. Google Play hizmetlerinin dinamik modül yüklemesi) kural bazında dışlanabilir (`excludeSources`).
  Sınır: kötü niyetli kod kendini bilinen bir kütüphane paketi adıyla gizleyebilir; kanıtta çağıran sınıf her zaman gösterilir.
- Fikstürde tüm kod saklanmaz: izlenen API önekleri, adresler, dikkat çekici stringler, paket adları ve dikkat çekici metot adları.
  İzleme listesi genişlerse gerçek APK'den fikstür yeniden çıkarılır (Pulsar TV APK'si proje klasöründe yerel tutulacak).
- Kaçak yayın tespiti: belirli alan adlarını önceden "kaçak" ilan etmek yerine IPTV panel kalıpları (get.php?username=, player_api.php,
  xmltv.php, stalker portal) kullanılır. `rules/data/rules/domains/kacak-yayin.json` listesi kaynak notuyla, incelenen örneklerden doldurulur.
- Karartma (kısa sınıf adları) tek başına zararlı sayılmaz (ağırlık 3); bilinen paketleyiciler kör nokta uyarısıdır (ağırlık 15).

## 2026-12-20 — V3: takipçi listesi
- Exodus Privacy takipçi veritabanının lisansı ikincil kaynaklara göre ODbL 1.0 (içerik DbCL 1.0): atıf + türetilmiş veritabanını
  ODbL ile paylaşma şartı var; uygulamaya gömmek bu şartlarla mümkün görünüyor.
- Ancak exodus-privacy.eu.org ve reports.exodus-privacy.eu.org bu geliştirme ortamının ağ ayarlarında kapalı; birincil kaynaktan
  lisans metni doğrulanamadı ve veri indirilemedi. Üçüncü taraf kopyaları kullanmadık.
- Karar: kendi takipçi listemizi yazdık (`rules/data/rules/trackers/takipciler.json`, 60 SDK; paket önekleri + ağ alan adları,
  SDK'ların herkese açık belgelerinden). Çevrimdışı, uygulama güncellemesiyle güncellenir.
- İleride (V9 ölçümüyle birlikte): Exodus listesi ODbL atfıyla eklenebilir. Bunun için ya ağ izni ya da Ekrem'in dosyayı
  sağlaması gerekir; o zaman Lisanslar ekranına ODbL atfı eklenir.
- Reklam kimliği istemcisi paketi (`com.google.android.gms.ads.identifier`) AdMob sayılmaz; reklam kimliği ayrı kuralla raporlanır.

## 2026-12-20 — V4: risk puanı modeli 1.0 (`rules/data/rules/puan-modeli.json`)
- **Kategori içi azalan toplam:** her kategoride bulgular ağırlığa göre sıralanır, i. bulgu `ağırlık·0,5^i` katkı verir.
  Gerekçe: aynı türden 10 izin, 10 kat daha tehlikeli değildir; ilk bulgu asıl bilgiyi taşır.
- **Kategori tavanları:** Cihaz kontrolü 60, Kişisel veri 50, Uygulama kurma 50, Kimlik/bütünlük 40, Ağ 30, Kör nokta 25,
  Takip 20, Dışa açık bileşen 10. Gerekçe: telefonun ele geçirilmesi ve veri hırsızlığı, takipten daha ağır zarar; yalnızca
  takipçi içeren bir uygulama tek başına "yüksek"e çıkmamalı.
- **Birleşimler (+10…+20):** uzaktan kurdurma + şifresiz bağlantı (araya girilip güncelleme değiştirilebilir), resmi olmayan
  imza + kendini güncelleme, banka truva atı (erişilebilirlik + üstte pencere/SMS/bildirim), fidye (cihaz yöneticisi + kilitleme),
  gizli kod (dinamik yükleme + paketleyici/uzak kaynak). Gerekçe: bu birleşimler tek tek bulgulardan daha güçlü zararlı işaretidir.
- **Doygunluk:** `puan = 100·(1−e^(−T/55))`. k=55: tek bir "çok yüksek" bulgu (40) ≈ 52 (yüksek), iki güçlü bulgu ≈ 75+.
- **Alt sınırlar:** imzası doğrulanamayan/imzasız dosya en az 75; ağırlığı ≥40 bulgu varsa en az 50.
- **Bantlar:** 0–19 düşük, 20–49 orta, 50–74 yüksek, 75–100 çok yüksek.
- Bu ağırlıklar V9'daki ölçümle (temiz/zararlı küme) yeniden ayarlanacak; değişiklikler regresyon testleriyle (`ScoreModelTest`) sabitlenir.
- Öneri metni (Advisor) "virüs var/yok" veya "güvenlidir" demez; düşük bantta bile "kesin güvenli anlamına gelmez" yazar.
- (Düzeltildi, V5) APK Röntgen kendini taradığında kendi arama listesindeki "su", "magisk" stringleri yüzünden "root arıyor"
  bulgusu çıkıyordu. Kural düzeltildi (paket adına göre dışlama YOK): `CODE_ROOT_SEARCH` artık aynı sınıfta hem root stringi
  hem de dosya kontrolü/komut çalıştırma (File.exists, Runtime.exec, ProcessBuilder) görülmesini şart koşar
  (`string_with_api` koşulu). Kendi taramamız artık 4/100 (yalnızca yerel kütüphane bilgisi).

## 2026-12-20 — V5: girdi yolları
- Paylaş menüsü: `IncelePaylas` activity-alias'ı ("APK Röntgen ile incele"), SEND (APK ve genel ikili dosya MIME türü) ve
  VIEW (content://, APK MIME). Dosya yalnızca okunur, uygulama önbelleğine geçici kopyalanır, analizden sonra silinir.
- İndirilenler: MANAGE_EXTERNAL_STORAGE kullanılmadı. İki yol:
  1) Klasör (SAF `OPEN_DOCUMENT_TREE`, kalıcı okuma izni, 2 alt seviye). Android 11+ "Download" kök klasörünün seçilmesine izin
     vermez; ekranda alt klasör seçilmesi öneriliyor.
  2) Çoklu dosya seçimi (SAF `OPEN_MULTIPLE_DOCUMENTS`): İndirilenler içindeki APK'ler doğrudan seçilebilir.
- Kurulu uygulamalar: `QUERY_ALL_PACKAGES` (Play'de kısıtlı izin) + `<queries>` ile başlatıcıda görünen uygulamalar.
  APK yolu `ApplicationInfo.sourceDir` (temel APK). Bölünmüş (split) APK'lerin kod içeren parçaları henüz taranmıyor
  (çoğu dil/ekran/işlemci parçasıdır); listede "+N parça" olarak görünür.
  **V11 (eski V10) öncesi açık karar:** Play çeşidinde QUERY_ALL_PACKAGES yerine yalnızca `<queries>` (başlatıcı uygulamaları; çoğu kullanıcı
  uygulamasını kapsar) önerilecek; GitHub çeşidinde tam liste kalabilir. Karar Ekrem'e V11'de sorulacak.
- APK Röntgen kendini tararken QUERY_ALL_PACKAGES izni nedeniyle "tüm uygulamaların listesini görebilir" bulgusu çıkar; bu doğru bir bulgudur.
- Toplu tarama uygulama açıkken sırayla (coroutine) yapılır, "Durdur" ile kesilebilir. Arka planda (WorkManager) tarama ve
  bildirim V7'deki güncelleme takibiyle birlikte ele alınacak. Raporlar yalnızca bellekte tutulur (tarama geçmişi V7).

## 2026-12-20 — V6: izolasyon ve dağıtım çeşitleri (Ekrem'in kararı: seçenek 1)
- Play politikası REQUEST_INSTALL_PACKAGES iznini yalnızca asıl işi uygulama kurmak olan uygulamalara veriyor (tarayıcı, ek destekli
  iletişim, dosya yönetimi/aktarımı, kurumsal cihaz yönetimi, yedekleme, telefon taşıma). Güvenlik tarayıcısı bu listede değil.
- **Karar (Ekrem, 2026-12-20): iki çeşit.** `github`: tam izolasyon, yalıtılmış alana tek dokunuşla kurma (REQUEST_INSTALL_PACKAGES,
  `app/src/github/AndroidManifest.xml`). `play`: aynı analiz ve yalıtılmış alan; APK yalıtılmış alanın İndirilenler'ine aktarılır,
  kurulum oradaki Dosyalar uygulamasıyla adım adım yapılır. CI, Play APK'sinde bu iznin olmadığını denetler.
- Sabit indirme linki (`releases/latest/download/apk-rontgen.apk`) GitHub çeşidini verir; Play çeşidi aynı sürümün
  `apk-rontgen-<sürüm>-play-test.apk` dosyasıdır. İki çeşit aynı paket adını kullanır (aynı anda kurulamaz).
- Yalıtılmış alan = Android iş profili; APK Röntgen yalnızca o profilin profil sahibi olur. Shelter (GPL-3.0) kodu kullanılmadı;
  her şey Android belgelerine göre yazıldı (GPL kararı gerekmedi).
  - Kurulum: `ACTION_PROVISION_MANAGED_PROFILE` + Android 12+ için `GET_PROVISIONING_MODE` / `ADMIN_POLICY_COMPLIANCE` ekranları.
    Sistem uygulamaları (Dosyalar, tarayıcı) profilde açık bırakılır.
  - Aktarım: kişisel taraftaki kopya APK'yi geçici olarak FileProvider ile paylaşır; profilin içindeki kopya çapraz profil niyet
    filtresiyle alır (yalnızca bu eylem, yalnızca ana profilden profile).
  - Yönetim profil içinden: dondur/çöz (`setApplicationHidden`), kaldır (sistem onay ekranı; REQUEST_DELETE_PACKAGES, normal izin),
    tamamen sil (profil sahibi `wipeData`: yalnızca profili siler).
  - Samsung Güvenli Klasör varsa alternatif olarak açma ve adım adım yönlendirme.
- Sınır (kullanıcıya da yazılıyor): yalıtılmış alan aynı telefonu ve internet bağlantısını kullanır; içindeki uygulama o alanda izin
  isteyebilir. Sanal makine kadar kapalı değildir.
- Bu ortamda emülatör yok; akış Galaxy S25+ üzerinde `docs/S25-DENEME.md` ile denenecek.

## 2026-12-20 — V6: kural ve model düzeltmeleri (kendi taramamızdan çıkan yanlış alarmlar)
APK Röntgen kendini tarayınca GitHub çeşidi 89, Play 77 ("çok yüksek") çıkıyordu. Kendimizi paket adıyla dışlamadık; kuralları
genel olarak doğru hale getirdik:
- **Cihaz yöneticisi ayrımı:** device_admin XML'i okunuyor (`deviceAdmins`, fikstür şeması 3). Kişisel alanda yetki isteyen klasik
  yönetici (`COMP_DEVICE_ADMIN`, 35) ile yalnızca kendi iş profilini kuran ve yetki istemeyen yönetici (`COMP_PROFILE_OWNER`, 6)
  ayrıldı. Profil sahibinin kilitleme/silme komutları yalnızca o profili etkiler; `CODE_DEVICE_LOCK_WIPE` artık klasik yönetici şartı arar.
- **Uzaktan kurdurma:** `CODE_REMOTE_INSTALL` artık INTERNET iznini de şart koşar (internetsiz uygulama bir şey indiremez).
- **REQUEST_INSTALL_PACKAGES tek başına 25 → 18:** izin tek başına yalnızca sistemin onay ekranını açtırır; asıl tehlike indirme +
  kurma zincirindedir ve o zincir ayrı kuralla (35) + birleşimlerle puanlanır.
- **Puan modeli 1.1 — önem sınırı:** birleşim/alt sınır yoksa, genel seviye en ağır bulgunun seviyesini ancak yeterli birikimle aşar
  (en ağır bulgu düşükse 4+, ortaysa 3+, yüksekse 2+ bulgu gerekir; aksi halde puan 19 / 49 / 74 ile sınırlanır).
  Gerekçe: yalnızca "düşük" bulgular gösterilen bir raporun "orta risk" demesi kullanıcıya çelişkili geliyordu.
- Sonuç: GitHub çeşidi 49 (orta: kurma izni, kaldırma izni, tüm uygulamaları görme, iş profili), Play çeşidi 19 (düşük).
  Sentetik riskli/tehlikeli örnekler değişmedi (95 / 98).

## 2026-12-20 — V7: yol haritası kaydı (Ekrem'in isteği)
- Ekrem: "SADECE riskli olup olmadığını göstermesin, bulduklarını ayıklayarak daha güvenli bir hâlini de sunsun" ve
  "kötü niyetli davranışı EN EN minimal düzeye indir". Bu yeni V7 oldu; eski V7–V10 birer kaydı (V8 geçmiş/fark, V9 arayüz,
  V10 yanlış pozitif, V11 = 1.0.0 Play). `docs/GOREV.md` özgün görev metni olarak değiştirilmedi.

## 2026-12-20 — V7: uygulama içi sanal alan yapılmadı (Ekrem onayladı)
- İstek: riskli APK'yi iş profili/Güvenli Klasör yerine APK Röntgen'in içinde çalıştırmak (Parallel Space/VMOS tarzı).
- Araştırma: VirtualApp açık kodu 2017'den beri güncellenmiyor ve ticari lisans istiyor; VirtualXposed GPL-3.0 ve en fazla Android 10;
  FBlackBox'ın bakımcısı projeyi bıraktı, lisans belirsiz; NewBlackbox Apache-2.0 ama Android 15+ sorunlu; SpaceCore kapalı kaynak;
  Android Virtualization Framework (pKVM/Microdroid) üçüncü taraf uygulamalara kapalı (yalnızca sistemle gelen uygulamalar).
- Güvenlik: sanal motorda misafir uygulama APK Röntgen'in UID'si ve izinleriyle çalışır; yalıtımı çekirdek değil motor yapar;
  misafire internet için APK Röntgen'e INTERNET izni gerekir (değişmez kural 1 bozulur).
- Karar: sanal motor yok. Bunun yerine iş profili tamamen APK Röntgen'den yönetilir ("APK Röntgen alanı": uygulamaları listele/aç,
  izin/internet/dondur/sil). Ekrem: "o kadar verimsizse yapma".

## 2026-12-20 — V7: koruma katmanları
- **Katman 1 (iki sürüm, APK değişmez):** profil sahibi olarak `setPermissionGrantState(DENIED)` (yalnızca çalışma anı izinleri;
  AD_ID ve INTERNET gibi normal izinler bu yolla engellenemez, ekranda yazılır), `DISALLOW_INSTALL_UNKNOWN_SOURCES`
  (GitHub'da varsayılan açık; APK Röntgen kendi kurulumu süresince kaldırıp sonuç gelince geri koyar; Play'de varsayılan kapalı,
  çünkü kurulum alandaki Dosyalar uygulamasıyla yapılır), isteğe bağlı `PERMISSION_POLICY_AUTO_DENY`.
- **Alan politikaları (bir kez, V6 alanlarına da):** kopyala-yapıştır, kişisel alandan paylaşım (APK Röntgen'in kendi aktarım
  filtresi korunur — cihazda doğrulanacak), hesap ekleme, SMS, giden arama, hata ayıklama kapalı; `setPermittedAccessibilityServices`
  ve `setPermittedInputMethods` boş liste (yalnızca sistem); rehber/takvim alanlar arası kapalı. Ekran görüntüsü ve kamera: seçenek.
- **İnternetsiz çalıştır:** alanda `VpnService`, yalnızca seçilen uygulamalar `addAllowedApplication` ile yönlendirilir, paketler
  okunup atılır; soket açılmaz, INTERNET izni gerekmez. Profil sahibi olarak `setAlwaysOnVpnPackage` (onay ekranı gerekmez,
  yeniden başlatmada sürer); olmazsa Android'in VPN onayı istenir. Liste boşsa VPN kurulmaz (boş liste "tüm uygulamalar" demektir).
  Yüksek/çok yüksek riskte varsayılan önerilir. Cihazda doğrulanacak (S25-DENEME.md).
  Play: VpnService için Play Console beyanı gerekir; V11'de Ekrem'e sorulacak.
- **Katman 2 (yalnızca GitHub; Play uygulamaların başka uygulamaları değiştirmesine izin vermez):** yeni `cleaner` modülü,
  `githubImplementation` ile yalnızca GitHub sürümüne girer. Kendi AXML yazıcımız (core-analysis), apksig ile yeniden imza.
  Cihaz anahtarı Android Keystore'da cihazda üretilir, dışarı çıkmaz (`LocalSigner`). Tek APK; parçalı (split) uygulamalar reddedilir.
- **Derin temizlik (DEX):** Ekrem'in "EN EN minimal" isteği üzerine (koordinatörün önceki "DEX yamalama yok" notunun yerine).
  Yalnızca bulguyla kanıtlanmış çağrılar: çağrı aynı imzalı statik sarmalayıcıya (`apkrontgen.kalkan.Kalkan`) yönlendirilir;
  sarmalayıcı hiçbir şey yapmaz veya "engellendi" hatası verir. `DexClassLoader`/`InMemoryDexClassLoader` boş kaynaklı alt sınıfa
  çevrilir. Uygulamanın kendi `install*` metodu (kanıtta geçen) boş gövdeye çevrilir. Bilinen kütüphaneler (gms, firebase, androidx,
  play core) dinamik yüklemede hariç. Yeniden taramada yalnızca APK Röntgen'in kendi ürettiği kopyada `apkrontgen.kalkan` kaynakları
  sayılmaz (dışarıdan gelen APK'de bu paket adı ayrıcalık sağlamaz). İmza/lisans/ödeme/bütünlük denetimi atlatma yok.
- **Lisans:** dexlib2 3.0.10 (BSD-3-Clause) + Guava (Apache-2.0) ve ek açıklama kütüphaneleri (Apache-2.0, checker-qual MIT).
  Hepsi yalnızca GitHub sürümüne girer; Lisanslar ekranında "yalnızca GitHub sürümünde" notuyla listelenir. GPL kod yok.
- **Kural düzeltmesi:** `COMP_VPN` artık INTERNET izni ister; INTERNET olmadan VPN servisi `COMP_VPN_LOCAL` (5, düşük):
  trafiği dışarı iletemez. Genel bir kural; paket adına göre kendi kendini hariç tutma yok. Kurallar 0.7.0.

## 2026-12-20 — V7: tablet (Ekrem'in isteği: Galaxy Tab S10+)
- Ekran genişliği ≥ 840 dp: toplu taramada liste solda, rapor sağda; tek raporda ve ana ekranda içerik ortalanmış en fazla 860/640 dp.
- Cihazda başka iş profili varsa (Android cihaz başına bir iş profili) kurulum yerine bu açıkça söylenir; Android 15+ Özel alan ayrı gösterilir.
- Güvenli Klasör kartı yalnızca alan kurulamıyorsa gösterilir (Ekrem iş profili/Güvenli Klasör sekmesiyle uğraşmak istemiyor).

## 2026-12-20 — V8: tarama geçmişi ve sürüm farkı
- Depolama: Room yerine uygulama klasöründe JSON dosyaları (`files/gecmis/<paket>/<zaman>.json`, kotlinx.serialization).
  Gerekçe: yeni bağımlılık ve ek açıklama işlemcisi gerekmez, veri küçük; sorgu ihtiyacı yok. Yedekleme ve cihaz aktarımı
  `data_extraction_rules` ile zaten kapalı. Paket başına 20, toplam 500 paket sınırı.
- Saklanan yalnızca özet: APK veya içeriği saklanmaz. Adresler yalnızca sunucu:port olarak (yol ve sorgu dizgisi saklanmaz;
  kullanıcı adı/parola içeren IPTV adreslerinin parametreleri geçmişe girmez).
- İmzalayan değişimi: iki taramanın sertifika parmak izleri hiç kesişmiyorsa. Anahtar döndürme (v3 soy ağacı) şimdilik
  ayrıca tanınmıyor; uyarı metni "resmi bir anahtar değişikliği duyurusu yoksa" diye yazıldı.
- Güncelleme algılama: Android 8+ `PACKAGE_REPLACED` yayınını başka uygulamalara manifestten iletmediği için açılışta
  `lastUpdateTime` > son tarama kontrolü. Arka planda çalışan bir izleyici yok (pil ve izin gerektirmemesi için).

## 2026-12-20 — V9: dil, paylaşım, bağımlılıklar
- Dil: Android `strings.xml` yerine kaynakta yan yana metin (`t("Türkçe", "English")`, core-analysis `i18n/Tr.kt`).
  Gerekçe: metinlerin çoğu saf JVM modüllerinde (kurallar, rapor, temiz kopya) üretiliyor ve testlerde de çalışması gerekiyor;
  Android kaynakları bu modüllerde yok. Seçim: sistem dili Türkçe → Türkçe, diğer tüm diller → İngilizce. Yalnızca paylaşım menüsü
  etiketi `values-en/strings.xml`'de (sistem menüsünde gösterildiği için).
- Rapor dili tarama anında belirlenir; geçmişte saklanan eski özetler kaydedildikleri dilde kalır.
- Paylaşım: PDF ve düz metin, `cache/paylas/` altında, FileProvider ile; görsel (ekran görüntüsü) paylaşım eklenmedi,
  PDF aynı içeriği eksiksiz ve aranabilir verdiği için.
- Bağımlılıklar: AGP 8.13.2 / Kotlin 2.2.21 / Compose BOM 2025.10.01 korunuyor. Güncel AndroidX ve kotlinx.serialization
  sürümleri Kotlin 2.4+ istiyor; bu, AGP 9 ve Gradle 9 geçişi gerektiriyor (DSL değişiklikleri). Geçiş V11'in ilk adımı;
  her sürüm kendi ara APK'siyle denenir.

## 2026-12-20 — V10: ölçüm yöntemi
- Bu ortamdan F-Droid ve üçüncü taraf GitHub depoları kapalı; popüler uygulama APK'leri indirilemedi. Temiz küme bu yüzden
  şimdilik sentetik + APK Röntgen'in kendi derlemeleri; asıl veri Ekrem'in telefonundan "Ölçüm için dışa aktar" ile gelecek.
- Cihaz dışa aktarımı: JSON Lines, satır başına tarama özeti + yükleyici paket + sistem uygulaması mı. Yalnızca kullanıcı
  paylaşırsa telefondan çıkar. Play Store / Galaxy Store / sistem uygulamaları "temiz" kabul edilir (yaklaşık bir etiket;
  mağazada zararlı uygulama da olabilir, bu ölçümde yanlış alarm oranını biraz kötümser gösterir).
- Puan yeniden hesaplama: bulgu kimliklerinden; kural ağırlığı/kategorisi/önemi kural dosyasından. Böylece ağırlık değişikliği
  APK'ler yeniden taranmadan karşılaştırılır. Sınır: değişen ağırlık yeni kural koşullarını (yeni bulguları) göstermez.
- Ağırlık ayarı yapılmadı: 5 temiz + 1 zararlı örnekle ayar yapmak aşırı uydurma olur. Gerçek zararlı küme (AndroZoo,
  MalwareBazaar gibi) hesap ve kullanım şartı gerektiriyor; kullanılırsa ikili dosyalar yalnızca yerel/geçici işlenir,
  repoya yalnızca hash ve fikstür girer — **Ekrem'in kararı.**

## 2026-12-21 — V11: araç zinciri geçişi (Ekrem'in onayı: "Önerilerle başla")
- Gradle 9.9.4, AGP 9.5.3 (yerleşik Kotlin desteği; `org.jetbrains.kotlin.android` eklentisi kaldırıldı),
  Kotlin 2.5.0, Compose BOM 2026.12.00, kotlinx.serialization 1.13.0, apksig 9.5.3, AndroidX core 1.20 /
  activity 1.13 / lifecycle 2.11. dexlib2 3.0.10 değişmedi.
- Güncel Compose/Material 3 sürümleri compileSdk 37.1+ istiyor: `compileSdk = 37.2`. **targetSdk 36'da kaldı:**
  targetSdk 37 davranış değişiklikleri getirir ve cihazda denenmeden yükseltilmez; Play'in 2027 hedef SDK şartı
  yaklaştığında ayrı bir ara sürümle yükseltilir.
- Lisanslar değişmedi (hepsi Apache-2.0); envanterdeki sürümler güncellendi.

## 2026-12-21 — V11: Play sürümü, küçültme, yayın paketi, zararlı ölçüm hattı
- **"İnternetsiz çalıştır" yalnızca GitHub sürümünde** (Ekrem'in onayladığı öneri). Play, VpnService'i ana işlevi VPN olan
  uygulamalara açıyor. Play sürümünde hizmet ve seçenek yok; izin kontrolü Play APK'sinde BIND_VPN_SERVICE bulursa CI'ı düşürür.
- **QUERY_ALL_PACKAGES Play sürümünde beyanla tutuluyor (Ekrem'in kararı, 2026-12-21: öneri seçildi).** Play bu kısıtlı izni
  beyanla "virüsten koruma/güvenlik taraması" uygulamalarına veriyor; simgesiz uygulamalar (zararlıların saklandığı yer) ancak
  bununla taranır. Beyan metni: docs/play/PLAY-BEYANLARI.md. Play reddederse geri dönüş: Play manifestinde izni kaldırıp
  yalnızca başlatıcı uygulamalarını taramak (`<queries>`).
- **R8 küçültme açık, karartma kapalı.** Kendi kodumuz, apksig ve dexlib2 tamamen korunur; yalnız kullanılmayan
  AndroidX/Compose/Kotlin kodu atılır. APK ~9,5 MB → ~2 MB. Okunur yığın izi, cihazdan veri çıkmadığı için Ekrem'in
  hata bildirimi için gerekli. Emülatör olmadığından küçültülmüş derleme cihazda denenir (S25-DENEME.md M).
- **Play AAB:** CI yalnızca yükleme anahtarı sırları varsa `bundlePlayRelease` üretir; anahtar çalıştırıcının geçici
  klasöründe açılır ve silinir. Play App Signing önerilir (uygulama imzası Google'da, yükleme anahtarı Ekrem'de).
- **Zararlı örnek ölçümü:** abuse.ch/AndroZoo/VirusTotal bu ortamdan kapalı. `:rules:fixture` + elle başlatılan iş akışı
  (MalwareBazaar, şifreli arşiv, geçici klasör, yalnız olgu çıkarma, ikili silinir). Hesap ve şartlar Ekrem'in kararı.
- Gizlilik politikası ve mağaza metinleri docs/play/ altında (TR/EN). Formları doldurmak ve yüklemek Ekrem'in adımı.

## 2026-12-21 — V12: zararlı tespiti odaklı model 2.0 ve arka planda tarama (Ekrem'in cihaz geri bildirimi)
- Ekrem: "amacımız paranoyak gibi her uygulamanın internetini kesmek değil, zararlı mı değil mi algılamak";
  Amazon 93, 1000Kitap 86, 112 Acil 74 aldı. Nedenler: (1) sıradan izinler toplanarak "çok yüksek"e çıkıyordu,
  (2) kütüphane kodu uygulama davranışı sayılıyordu (Sentry RootChecker, React Native geliştirici sunucusu adresleri,
  Media3 dashif.org şema adresleri, IMA/Dynamite kod yükleme), (3) CALL_PHONE "arama geçmişi" sayılıyordu,
  (4) Firebase yapılandırma adresi "uzaktan güncelleme kaynağı" sayılıyordu.
- **Puan modeli 2.0:** puanı zararlı yazılım belirtileri belirler (erişilebilirlik, cihaz yöneticisi, bildirim okuma,
  SMS, arama geçmişi okuma, uzaktan kurdurma, kod yükleme, paketleyici, imza sorunları, hata ayıklanabilir sürüm…).
  Sıradan izinler, takipçiler, WebView, şifresiz bağlantı, root denetimi, komut çalıştırma vb. "gizlilik notu":
  hepsi birlikte en fazla 10 ham puan (tek başına en fazla 17, Düşük). Önem sınırı yalnız belirtilere bakar.
  CODE_DYNAMIC_LOADING 30 → 20 (büyük uygulamalar kendi ek DEX'lerini yükler); gizli kodla birleşimi (paketleyici,
  gömülü paket, uzaktan kurdurma) +15.
- **Bilinen kütüphaneler** (`rules/data/rules/kutuphaneler.json`): libraryAware kurallarda bu paketlerdeki kod
  sayılmaz. Sınır: zararlı bir uygulama kendi sınıfına bu adları verebilir; belirti kurallarından yalnız kod yükleme
  ve ekran kaydı libraryAware, uzaktan kurdurma ve SMS gönderme değil.
- **Şema/şablon adresleri** (dashif.org, w3.org, xmlns, %s geliştirici sunucusu, g.co belge bağlantıları…) şifresiz
  adres sayılmaz. Firebase yapılandırma adresi yalnız resources.arsc'deyse sayılmaz.
- **PERM_CALL_PHONE** ayrıldı (arama başlatma, gizlilik notu); PERM_CALL_LOG yalnız arama geçmişini okuma/izleme.
- **Kurulum kaynağı puanı değiştirmez** (Ekrem: "playden kurulması otomatikman düşürmemeli riski"). Yalnız bilgi
  satırı ve öneri dili ("kurmayın" yerine "kaldırmanızı öneriyoruz"; mağazadan kurulana "resmi mağazadan kurun" denmez).
- **Öneriler:** zararlı belirtisi yoksa (Düşük/Orta) "kurmayın", yalıtma, internetsiz çalıştırma ve izin reddi
  önerilmez. Koruma seçenekleri Yüksek/Çok yüksekte açık, diğerlerinde "Koruma seçeneklerini göster" düğmesinin arkasında.
- **Arka planda tarama:** toplu tarama süreç boyunca tek örnekte yürür; ön plan hizmeti (dataSync) ilerleme bildirimi ve
  "Durdur" düğmesi gösterir. Yeni izinler: FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC, POST_NOTIFICATIONS
  (ağ izni değil). Uygulama kapanırsa, aynı kural sürümüyle ve uygulama güncellenmeden yapılan taramalar geçmişten
  "tarandı" gelir, kalanlar taranır. Play'e dönülürse dataSync türü için beyan gerekir (şimdilik yalnız GitHub önceliği).
- Regresyon: `fixtures/gercek/` (Ekrem'in raporlarından yeniden kurulan olgular, ikili dosya yok), RealAppFixtureTest.

## 2026-12-21 — V13: ikinci profil olmadan ana telefonda koruma (Ekrem: "iş profili verimsiz", "EN İYİ yol buysa uygula")
Karşılaştırma (S25+ / Tab S10+, One UI 7–8, root yok):
| Yol | Gerçek koruma | Zahmet | Sonuç |
|---|---|---|---|
| **Shizuku (kablosuz hata ayıklama, kabuk yetkisi)** | İnternet (Android güvenlik duvarı), izin geri alma + AppOps, arka plan, askıya alma | Shizuku kurulumu bir kez; telefon yeniden başlayınca "Başlat" | **Seçildi** |
| Dhizuku / profil olmadan cihaz sahibi | En güçlü (politikalar) | Telefonda hesap olmamalı → fiilen sıfırlama | Reddedildi (sıfırlama) |
| Android 15 Özel Alan | İkinci profil kadar | One UI'da yok (Samsung Güvenli Klasör sunuyor); yine ikinci profil | Reddedildi |
| Knox SDK | Güçlü | Kurumsal lisans/MDM | Reddedildi |
| Sanal motor / erişilebilirlik | Zayıf, güvensiz | — | Daha önce reddedildi |
| Yalnız yerel VPN (Shizuku yoksa) | Yalnız internet | VPN onayı bir kez; kişisel VPN ile çakışır | Yedek katman |
- Katmanlar (Koruma.kt): internet `cmd connectivity set-chain3-enabled` + `set-package-networking-enabled false`
  (Android yeniden başlatmada siler; APK Röntgen açılınca Shizuku hazırsa yeniden uygulanır); izinler `pm revoke` +
  `pm set-permission-flags user-fixed` + AppOps `ignore` (kamera, mikrofon, konum, rehber, SMS, arama kaydı, pano,
  üstte pencere, uygulama kurdurma, kullanım erişimi); arka plan RUN_IN_BACKGROUND/RUN_ANY_IN_BACKGROUND `ignore` +
  bekleme grubu `restricted` + durdurma; askıya alma `pm suspend`. Hepsi geri alınabilir ("Korumayı kaldır").
- "Kur ve koru": dosyadan gelen APK ana profile kurulur, koruma ilk açılıştan önce uygulanır.
- Kabuk hizmeti yalnızca pm/appops/cmd/am komutlarını çalıştırır ve yalnızca APK Röntgen'in oluşturduğu komutları alır.
- İş profili kaldırılmadı; isteğe bağlı. Yalnız GitHub sürümü; Play sürümünde Shizuku yok.
- Sınır: Shizuku kapalıyken (yeniden başlatmadan sonra) internet kuralı silinir; izin, arka plan ve askı ayarları kalıcıdır.

## 2026-12-22 — V15: zararlı davranış kalıpları (model 2.1)
- Tek tek bulgular yerine aile davranışları: banka truva atı, dropper, casus yazılım, abonelik dolandırıcılığı,
  cihaz yöneticisi kötüye kullanımı (fidye). Her kalıp gruplardan oluşur; her grupta en az N bulgu gerekir.
  Kalıp eşleşince ek puan ve alt sınır (banka/fidye 80, diğerleri 60). COMBO_BANKER ve COMBO_RANSOM kalıplara taşındı.
- Kalıplar gizlilik notlarını da kullanır (ör. casus: SMS/arama kaydı + mikrofon/rehber + gizlenme). Tek başına
  bir izin puanı yükseltmez; yalnız birleşim yükseltir.
- Yeni kurallar: CODE_BANK_TARGETS (en az 3 banka/cüzdan paket adı; DEX çıkarıcı bu adları artık topluyor),
  CODE_OPERATOR_CHECK (operatör okuma, gizlilik notu), ADMIN_DISABLE_RESIST (onDisableRequested).
- Bilinen sınır: casus kalıbı, arama kaydı ve SMS okuyan meşru arayan-kimliği uygulamalarında (ör. Truecaller benzeri)
  tetiklenebilir; rapor bunu kalıp olarak gösterir, karar kullanıcıdadır. Uygulama mağazaları dropper kalıbına uyabilir.
- Sentetik fikstürler: fixtures/kalip/ (ikili dosya yok). Temiz kümede (gerçek uygulamalar dahil) hiçbir kalıp tetiklenmiyor.

## 2026-12-22 — V18: imzalı çevrimdışı kural paketi
- Kurallar, alan adı/takipçi/kütüphane listeleri ve puan modeli tek `.arpack` dosyasında; ECDSA P-256 (SHA-256) imzalı.
  Ed25519 yerine ECDSA: Android 8+ (minSdk 26) dahil her sürümde yerleşik.
- İnternet yok: paket GitHub sürüm sayfasından elle indirilir, Hakkında > Kural paketi ile (dosya seçici) içe aktarılır.
- Uygulama yalnızca APK'ye gömülü açık anahtarla doğrulanan paketi kabul eder; değiştirilmiş, başka anahtarla imzalanmış
  veya bozuk paket reddedilir (testli). Paket her yüklemede yeniden doğrulanır; doğrulanamazsa yerleşik kurallar kullanılır.
- Geri alma koruması: kullanılan paketten eski veya aynı sürümlü paket reddedilir; "Yerleşik kurallara dön" her zaman var.
- Paket sürümü = CI çalıştırma numarası (artan). Rapordaki kural sürümü yazısına "· paket N" eklenir.
- Anahtar: `APK_RONTGEN_RULEPACK_KEY` sırrı (Ekrem, ANAHTARLAR.md); yoksa repodaki test anahtarı (herkese açık).
  Test anahtarıyla derlenen APK bunu Hakkında ekranında belirtir.

## 2026-12-22 — V19: açıklanabilir rapor
- Raporun başında tek zincir: karar cümlesi → gerekçe → bulgu → kanıt. Gerekçe önceliği: zararlı davranış kalıbı,
  yoksa "birlikte daha tehlikeli" birleşimi, yoksa en ağır 3 belirti; hiçbiri yoksa "belirti bulunmadı" ve sınır cümlesi.
- Her kanıtın kaynağı yazılır (manifest izni, manifest ayarı, koddaki sınıf/yöntem, koddaki metin, adres, sertifika, bileşen,
  takipçi) ve "neden önemli" açıklaması bulgunun kendi açıklamasıdır. Gerekçe başına en çok 4 kanıt; tam liste aşağıda.
- Ekran, metin ve PDF aynı `Explanation` nesnesinden üretilir (tek kaynak).
- "Kesin güvenli", "definitely/completely safe", "virüs yok" gibi ifadeler raporda ve uygulama metinlerinde yasak; test
  hem üretilen raporları hem kaynak koddaki kullanıcı metinlerini tarar. Eski "kesin güvenli demez" cümleleri
  "güvenlik garantisi vermez / zararsız olduğunu kanıtlamaz" olarak değiştirildi.

## 2026-12-22 — V17: kurulum ve güncellemede otomatik tarama
- Android 8+ kurulum yayınlarını uyuyan uygulamalara iletmez; sürekli çalışan servis pil ve bildirim maliyeti yüzünden reddedildi.
  Seçilen yol: sistemin değişen paket listesi (`getChangedPackages`, API 26+) tek bir periyodik işle (JobScheduler, en sık
  15 dakikada bir) okunur. Uygulama açıkken kurulum yayını da dinlenir ve tarama hemen başlar. Ek kütüphane yok.
- İş yeniden başlatmada korunsun diye `RECEIVE_BOOT_COMPLETED` izni eklendi (Android'in JobScheduler için şartı).
  Uygulamanın kendi taramasında bu izin gizlilik notu olarak görünür.
- İlk açılışta mevcut uygulamalar taranmaz (taban çizgisi); yalnızca sonradan kurulan/güncellenenler. Dokunulmamış sistem
  uygulamaları, APK Röntgen'in kendisi ve aynı kural sürümüyle zaten taranmış güncellemeler atlanır. Tek çalıştırmada en çok
  12 uygulama; kalanlar kuyrukta bekler.
- Bildirim: kalıp eşleşen veya Yüksek/Çok yüksek → "Zararlı görünüyor"; Orta → "Şüpheli" (ikisi sesli, uygulama başına);
  diğerleri tek sessiz özet bildirimde "zararlı belirtisi yok … zararsız olduğunu kanıtlamaz". Dokununca rapor açılır.
- Hakkında ekranında açılıp kapatılır; varsayılan açık.
- Sürüm numaraları yapım sırasına göre artar: V17 1.9.0 (yol haritasında 1.6.0 yazıyordu; 1.8.0'ın üstüne kurulabilsin diye).

## 2026-12-22 — V20: koruma iyileştirmeleri ve tablet düzeni
- Yeniden başlatma: Android internet engelini siler ve Shizuku kapanır. Açılışta (BOOT_COMPLETED, yalnızca GitHub sürümü)
  internet korumalı uygulama varsa "Shizuku'yu başlatın, korumalar bekliyor" bildirimi ("Shizuku'yu aç" düğmesiyle).
  APK Röntgen süreci açıkken Shizuku bağlanınca korumalar kendiliğinden yeniden uygulanır ve bildirim kalkar.
  İzin kilitleri, arka plan kısıtı ve askıya alma yeniden başlatmada kalıcıdır.
- Toplu işlemler: "Tüm korumaları kaldır" (onaylı; önceki ayarlar saklanır, "Toplu kaldırmayı geri al" aynısını yeniden
  uygular) ve "Seçilenleri askıya al" (onay kutularıyla).
- Tablet: koruma ekranı ≥840 dp'de iki bölme; rapor ≥1000 dp'de iki bölme (solda karar/gerekçe/öneri, sağda bulgular).
  Toplu tarama zaten iki bölmeliydi.
- Öneri metinlerinde "iş profili / Güvenli Klasör" yerine raporun altındaki koruma seçenekleri önerilir (Ekrem: iş profili verimsiz).

## 2026-12-23 — V22 (2.1.0): ölçüm kümesi ve ayar (V16'nın cihazsız kısmı)
- Temiz küme için üçüncü taraf APK'lara erişim kapalı (F-Droid, GitHub depoları; bir depoyu oturuma ekleme isteği de
  reddedildi). Yerine gerçek SDK'larla derlenen 10 meşru örnek uygulama: ebeveyn denetimi ve uygulama deposu tasarımı
  gereği "riskli" etiketli. Uygulamalar dağıtılmaz; repoda kaynak ve çıkarılmış olgular var.
- Zararlı küme: kamuya açık raporlardaki davranışlara göre sentetik fikstür üreteci (gerçek örnekten kod veya ikili yok).
- Karartılmış kaynak kuralı, SMS varsayılan uygulama istisnası, ağırlık ve kalıp değişiklikleri: docs/olcum.md (V22).
- Asıl doğrulama hâlâ Ekrem'in telefonundaki gerçek uygulamalarla yapılacak (V16'nın cihaz kısmı).

## 2026-12-23 — V23 (2.2.0): bozuk ve kasıtlı bozulmuş girdilere dayanıklılık
- Kendi fuzz aracımız (`core-analysis` `Fuzz`, `./gradlew :core-analysis:fuzz`): tohum APK'lerin manifest, resources.arsc,
  classes.dex parçaları ve APK'nin kendisi (ZIP merkezi dizini dahil) rastgele bozulur; 7 mutasyon türü (bit çevirme,
  rastgele bayt, sayaç/ofset alanlarına uç değerler, kesme, çoğaltma, silme, sıfırlama). Ölçüt: yalnızca kontrollü
  istisna (OutOfMemoryError / StackOverflowError yok), her girdi 3 s içinde, 256 MB yığın ve 1 MB iş parçacığı yığını.
- Bulunan ve düzeltilen hatalar:
  1. DEX: bozuk sınıf verisi milyonlarca metodu aynı koda gösterebiliyordu (dakikalarca tarama). Aynı kod bir kez taranır,
     toplam iş dosya boyutuyla sınırlı ("DEX iş sınırı"), sayılar kalan bayta göre denetlenir.
  2. DEX: bozuk payload boyutunda program sayacı taşıp sonsuz döngüye girebiliyordu. Genişlik kalan koddan büyükse durur.
  3. Manifest: 200 000 seviye iç içe XML'de ağaçta gezinme yığını taşırabilir ve karesel sürebilirdi. Gezinme yinelemeli;
     256 seviyeden derin elemanlar ağaca alınmaz ve raporda "olağandışı derin iç içe" uyarısı çıkar.
- Özel saldırgan girdiler de sınanır: 200 MB'a açılan zip/dex bombası, 60 000 dosya, 200 DEX, derin manifest.
- Sonuç: 40 000 rastgele bozuk girdi (6 tohum, 3'ü gerçek SDK'lı örnek uygulama) + 5 özel girdi, 0 hata; en yavaş 0,8 s.
  CI'da her derlemede sabit tohumla 1 200 girdi + özel girdiler (`DayaniklilikTest`).

## 2026-12-23 — V24 (2.3.0): büyük APK, bölünmüş APK ve paketler
- Ölçüm aracı: `./gradlew :core-analysis:perf --args="<apk>..." -PperfHeap=64m` (3 tarama, süre ve tepe yığın).
- Sentetik büyük APK (bu ortamda gerçek büyük APK'lere erişim yok): 109 MB, 15 DEX (gerçek SDK'lı örnek uygulamaların
  DEX'leri), 43 884 sınıf, 70 MB sıkıştırılamaz varlık, 24 MB yerel kütüphane, v2/v3 imzalı.
  Geliştirici makinesinde ~1,2–1,8 s; 24 MB yığınla bile tamamlanıyor (DEX'ler sırayla okunuyor, tek seferde biri bellekte).
  Telefonda (ARM, daha yavaş disk) kabaca 3–5 kat daha uzun sürmesi beklenir; bu tahmin, cihazda ölçülmedi.
- Kurulu uygulamalar: önceden yalnızca ana APK (base.apk) taranıyordu. Özellik modülleri kendi DEX'lerini parça APK'lerde
  (splitSourceDirs) taşıyabilir; artık parçaların DEX'leri, yerel kütüphaneleri ve gömülü paketleri de taranıyor.
  Parçalardan biri ana APK'den farklı anahtarla imzalıysa raporda uyarı çıkar.
- APKS/XAPK/APKM paketleri (APK siteleri böyle dağıtır): kökte manifest yoksa ve içinde APK'ler varsa paket geçici klasöre
  açılır (en çok 64 parça, toplam 1 GB), ana APK (base.apk veya config/split olmayan ilk APK) ve parçalar birlikte incelenir,
  geçici klasör hemen silinir. Dosya seçici, klasör taraması ve paylaşım menüsü bu uzantıları kabul eder.

## 2026-12-23 — V25 (2.4.0): yeni zararlı kalıplar (açık raporlardan)
- Kaynak yalnızca kamuya açık araştırma raporlarındaki davranış tarifleri; ikili dosya, hash listesi veya örnek indirilmedi
  (bu ortamdan örnek kümelerine erişim yok; ayrıca kural 8). Fikstürler sentetik ve zararsız.
- Yeni kurallar: CODE_CLIPBOARD_HIJACK (30), CODE_SEED_OCR (30), CODE_NFC_CARD_READ (10, bilgi), COMP_INCALL_SERVICE (15, bilgi).
  Yeni kalıplar: PAT_CLIPPER, PAT_SEED_STEALER, PAT_NFC_RELAY, PAT_CALL_HIJACK (her biri en az 70 puan).
- PERM_CALL_LOG, uygulama arama servisi (BIND_INCALL_SERVICE) taşıyorsa sayılmaz: arama geçmişi arama uygulamasının işi.
  PERM_SMS için böyle bir istisna yok (FakeCall da SMS ister); olcum.md'de sınır olarak yazıldı.
- İzlenen API'lere android.nfc., android.telecom. ve metin tanıma (ML Kit / GMS Vision) eklendi; dikkat çeken dizgilere
  kripto adresleri ve kurtarma ifadesi sözcükleri eklendi (raporda kanıt olarak görünür).
- Yanlış alarm kontrolü: her aile için gerçek SDK'larla derlenmiş meşru karşılık (arama uygulaması, kripto cüzdan,
  NFC'li kimlik okuyucu). Ölçüm: temiz 19 örnekte Yüksek+ %0, zararlı 17 örnekte Orta altı %0.

## 2026-12-23 — V26 (2.5.0): test kapsamı
- Kapsam ölçümü JaCoCo ile (EPL-2.0, yalnızca derleme aracı; APK'ye girmez, JUnit gibi Lisanslar ekranında yok).
  `./gradlew jacocoTestReport` ve özet için `python3 tools/kapsam.py` (`--kacan <Sınıf>` kaçan satırları listeler).
- CI'da alt sınır: core-analysis satır %94 / dal %74, rules %88 / %70, cleaner %88 / %60 (ölçülenin biraz altı).
  Kapsam düşerse derleme kırmızı olur; HTML raporu "test-kapsami" olarak yüklenir, özet iş özetine yazılır.
- Uygulama katmanı için Robolectric denendi: Maven Central, Android çerçevesi jar'larını bu ortama indirtmiyor
  (IP başına indirme sınırı). Bunun yerine Android'e bağlı olmayan karar mantığı test edilebilir modüllere taşındı:
  - Tarama geçmişi dosya düzeni → `rules/HistoryRepository` (tekrar kaydı önleme, paket başına ve toplam sınır,
    sayısal sıralama, aynı milisaniyede iki tarama, bozuk kayıt, kötü niyetli paket adının kök dışına çıkamaması).
    Düzeltilen iki hata: zaman damgaları metin olarak sıralanıyordu (basamak sayısı değişince yanlış sıra);
    aynı milisaniyedeki ikinci tarama ilkinin üzerine yazıyordu.
  - Kural paketi içe aktarma kararı → `RulePack.acceptImport` (boyut, imza, geri alma koruması).
  - Sınırlı dosya kopyalama → `core/io/BoundedCopy` (sonsuz akışta durma).
- Maven Central hem bu ortamda hem GitHub Actions'ta zaman zaman 429 döndürüyor (V26'nın ilk CI'ı bu yüzden kırmızı).
  Depolara Maven Central'ın Google aynası (maven-central.storage-download.googleapis.com) eklendi; Maven Central yedek
  olarak kalıyor. Aynı paketler, aynı sürümler; Gradle'ın sağlama denetimi değişmedi.
- Yeni testler: İngilizce rapor kapsamı (her fikstürde kural, kalıp ve birleşim metinleri İngilizce), temiz kopyanın
  hata yolları (manifest yok, ZIP değil, bozuk manifest; yarım dosya kalmaz), iki dilde uyarılar.

## 2026-12-23 — V27 (2.6.0): reklam dolandırıcılığı kalıbı
- Yeni kural CODE_TOUCH_INJECTION (12): uygulamanın kendi kodu hem MotionEvent.obtain hem dispatchTouchEvent
  (View/ViewGroup/WebView) veya Instrumentation.sendPointerSync kullanıyor. Bunun için yalnızca bu yöntemler izleniyor
  (MotionEvent ve View sınıflarının tamamını izlemek her uygulamada çok sayıda kayıt üretirdi).
- Yeni kalıp PAT_AD_FRAUD (en az 55): dokunma üretimi + reklam ağı veya web köprüsü + simge gizleme veya bindirme.
- Kalıp gruplarına `certainOnly` seçeneği eklendi: grup yalnızca kaynağı belirsiz olmayan bulguları sayar. Nedeni:
  AdMob'un kendi (karartılmış) kodu web köprüsü ve bileşen açma/kapama içeriyor; meşru reklamlı okuyucu kalıba giriyordu.
  Bedeli: kendi kodunu da karartan zararlı kalıba girmeyebilir (olcum.md'de sınır olarak yazıldı).
- Ölçüm: temiz 20 örnekte Yüksek+ %0 (reklamlı okuyucu 44, Orta), zararlı 18 örnekte Orta altı %0.

## 2026-12-23 — V28 (2.7.0): uygulama katmanı testleri
- Robolectric (MIT) ve Compose UI test kütüphaneleri (Apache-2.0) yalnızca testlerde; yayın APK'lerine girmez
  (ui-test-manifest yalnızca hata ayıklama derlemesinde). V26'da indirilemeyen Robolectric, Android çerçevesini
  Maven Central'ın Google aynasından alacak şekilde ayarlandı (`robolectric.dependency.repo.url`).
- Yeni testler (her iki sürüm): tarama geçmişi uygulama klasöründe kalır; kural paketi uçtan uca içe aktarma, geri alma
  reddi, bozuk paketin etkin paketi bozmaması, yerleşik kurallara dönüş; dışarıdan gelen APK'nin geçici kopyasının
  hata olsa da silinmesi; okunur hata cümleleri; paylaşılan metin raporu ("kesin güvenli" yok, önbellekte birikmez);
  izin önerileri yalnızca bildirilmiş çalışma anı izinleri; rapor ekranı telefon ve tablet (iki bölme) düzeni.
  GitHub sürümüne özel: koruma ayarlarının saklanma biçimi.
- Kural paketi testi, CI'da sır varsa gerçek kural anahtarıyla (geçici dosya), yoksa repodaki test anahtarıyla imzalar.
- Düzeltme: PDF rapor üretiminde hata olursa yerel PDF belleği artık her durumda bırakılıyor.
- PDF çizimi Robolectric'te desteklenmiyor; PDF yalnızca cihazda denenebilir (S25-DENEME'deki paylaşım adımı).

## 2026-12-26 — V29 (2.8.0): ayrık değerlendirme
- Ölçüt önce yazıldı (docs/degerlendirme.md): ayrık temiz kümede Yüksek+ ≤ %5, ayrık zararlıda Orta altı ≤ %10 ve Yüksek+ ≥ %80.
- Ayrık temiz küme: Android SDK öykünücü kalıbındaki (android-35, AOSP, Apache-2.0) 24 kullanıcı uygulamasının olgu
  dosyaları (fixtures/ayrik/temiz-aosp). APK'lar repoya girmedi. F-Droid bu ortamdan erişilemiyor.
- Ayrık zararlı küme ölçülemedi: gerçek örneğe erişim yok; kuralları görmeyen ayrı bir çalışmayla açık raporlardan olgu
  dosyası yazdırma denemesi bir güvenlik denetimince durduruldu ve başka yoldan denenmedi. Eksik olarak yazıldı.
- İlk temas (imza nötr): %12,5 yanlış alarm, eşik aşıldı. Düzeltmeler: PERM_SMS yalnızca okuma/alma; yeni PERM_SMS_SEND (15,
  arama uygulaması ve varsayılan SMS uygulamasında sayılmaz); CODE_TOUCH_INJECTION bilgi notu. Sonrası %4,2 (küme artık görülmüş).
- Genel test anahtarı kuralı (SIG_PUBLIC_TEST_KEY) değişmedi: kullanıcının kurduğu bir uygulama için bu anahtar, imzayı
  herkesin atabileceği anlamına gelir. Değerlendirmede ayrı raporlanıyor.
- Model 2.5, kurallar 0.12.0.

## 2026-12-26 — V30 (2.9.0): kanıt kapısı ve kötü niyet işaretleri
- İkinci ayrık temiz kümede (Google imzalı 20 uygulama) ilk ölçüm %75 yanlış alarm verdi. Nedeni: puan, izin ve yetkilerin
  toplamından "Yüksek" üretiyordu. Model 3.0: kalıp yoksa puan en çok 49; kalıplar bir kötü niyet işareti ister
  (ayrıntı ve önce/sonra tablosu docs/degerlendirme.md).
- Bedel: yazar zararlı fikstürlerinde Yüksek+ 18/18 → 8/18. Düşenler V30Beklenti.kt'de nedeniyle; testler bunu doğrular.
- Kripto adres doğrulaması (Base58Check, bech32); kod paylaşım kuralında geri döngü/yerel ağ hariç.
- Uygulama/paket adı muafiyeti, kurulum kaynağı ve yayıncı imzası kullanılmadı.

## 2026-12-26 — V31 (2.10.0): aynı sınıfta davranış birleşimi
- Düşen on yazar fikstürü tek tek incelendi. Altısında aynı sınıfta birlikte görülen davranış var ve bu birleşim temiz
  geliştirme kümelerinde hiç görülmüyor: operatöre göre SMS, kilitleme + şifre değiştirme, web sayfasına sahte dokunma,
  su komutu + dış kod yükleme, telefon uygulaması olmayan arama ekranı + erişilebilirlik. Bunlar ilgili kalıbın kötü
  niyet işareti oldu; root yükleyici yeni kalıp. Yakalama 8/18 → 14/18 (%78, eşik %80'e ulaşmadı).
- Çıkarıcı: davranış API'leri sınıf başına sınırsız (`behaviourClasses`), rehber erişimi ve su yolu yeni olgu. Eski
  olgularda kural en çok 5 kaynaklı listelerin kesişimine bakar (eksik kalabilir).
- Başlatıcı simgesini gizleme olgusu denendi; temiz 48 uygulamanın 9'unda da var, kural yapılmadı.
- Yakalanamayan dört örnek (casus, takip yazılımı, SMS solucanı, Joker tipi abonelik) ve gereken olgular degerlendirme.md'de.
- 49 sınırı gevşetilmedi; temizdeki %0'ı tek başına bu sınır belirliyor (sınırsız ölçüm %45–%88).

## 2026-12-26 — V32 (2.11.0): ölçüm hattı ve rapor dili
- Kural ayarı durdu: eldeki kümeler görülmüş; yeni kural için telefon ölçüm dosyası beklenecek. Yöntem ölçümden önce
  degerlendirme.md'ye yazıldı ("temiz" etiketi varsayım).
- Ölçüm dosyası gzip'li JSON Lines; her kayıt taramanın tüm olgularını taşır, ölçüm güncel kurallarla yeniden yapılır.
  Olgusuz eski dosyada o sürümde olmayan kurallar adıyla bildirilir (kurallara `since` alanı). Dosya yalnızca
  kullanıcı paylaşırsa çıkar; ekrandaki açıklama teknik olguları da sayıyor.
- Kalıpsız ama en az 5 izleme yetkisi birleşen raporda başlık ve özet bunu söyler; puan/seviye/öneri değişmez,
  yalıtma önerilmez.

## Lisans envanteri
| Bileşen | Sürüm | Lisans | Nerede | Not |
|---|---|---|---|---|
| Kotlin stdlib | 2.5.0 | Apache-2.0 | tüm modüller | |
| kotlinx.serialization-json | 1.13.0 | Apache-2.0 | core-analysis, rules, app | |
| AndroidX core/activity/lifecycle | 1.20 / 1.13 / 2.11 | Apache-2.0 | app | |
| Jetpack Compose + Material 3 (BOM 2026.12.00, Material 3 1.5.0) | — | Apache-2.0 | app | |
| apksig | 9.5.3 | Apache-2.0 | core-analysis | İmza doğrulama (v1–v4), sertifika okuma |
| JUnit 4 | 4.13.2 | EPL-1.0 | yalnızca testler | APK'ye girmez |
| JaCoCo | 0.8.14 | EPL-2.0 | yalnızca derleme (test kapsamı) | APK'ye girmez |
| Robolectric | 4.18.1 | MIT | yalnızca testler (app) | APK'ye girmez |
| Compose UI Test (ui-test-junit4, ui-test-manifest) | BOM 2026.12.00 | Apache-2.0 | yalnızca testler / hata ayıklama derlemesi | Yayın APK'sine girmez |
| dexlib2 (smali) | 3.0.10 | BSD-3-Clause | cleaner (yalnızca GitHub sürümü) | DEX okuma/yazma, derin temizlik |
| Guava + failureaccess | 31.1-android / 1.0.1 | Apache-2.0 | cleaner (GitHub) | dexlib2 bağımlılığı |
| jsr305, error_prone_annotations, j2objc-annotations | 3.0.2 / 2.11.0 / 1.3 | Apache-2.0 | cleaner (GitHub) | yalnızca ek açıklamalar |
| checker-qual | 3.12.0 | MIT | cleaner (GitHub) | yalnızca ek açıklamalar |
| Shizuku API (api, provider, aidl, shared) | 13.1.5 | MIT | app (yalnızca GitHub) | V13: ana telefonda koruma; Shizuku uygulamasıyla bağlantı |
