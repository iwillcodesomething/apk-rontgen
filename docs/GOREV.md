# GÖREV: "APK Röntgen" — cihaz içi APK güvenlik analiz ve izolasyon uygulaması (Android)
(Ekrem'in 20.12.2026 tarihli istemi; ana kanalda son düzeltmeler yapıldı. Düzeltmeler [DÜZELTME] ile işaretli.)

## Amaç
Kullanıcı bir APK'yi kurmadan ÖNCE, tamamen telefonun içinde analiz eden; sade Türkçe risk raporu ve 0–100 risk puanı veren; riskli APK'yi tek dokunuşla izole bir iş profiline kurabilen bir Android uygulaması. Hedef kitle teknik olmayan kullanıcı: rapor "virüs var/yok" demez, "neyi yapabilir, neden riskli, ne yapmalısın" der.

## Değişmez kurallar
1. Harici API YOK. Hiçbir analiz verisi, dosya veya hash cihaz dışına gönderilmez. Uygulama INTERNET izni almaz.
2. Takip, analitik, reklam SDK'sı YOK.
3. Rapor asla "kesin güvenli" demez; risk seviyesi ve gerekçesi verir. Statik analizin sınırları (sonradan indirilen kod, şifrelenmiş/paketlenmiş kod görülemez) raporda belirtilir.
4. Her bulgu kanıtlı olmalı: hangi izin / hangi sınıf / hangi string / hangi adres.
5. Kullanılan her açık kaynak bileşenin lisansını kontrol et, KARARLAR.md'ye yaz, uygulama içinde "Lisanslar" ekranında göster.
6. Kullanıcıyı uğraştırma: her sürümde GitHub Actions ile imzalı test APK'si üret, indirme linkini doğrudan sohbete koy. Her düzeltme kendi ara test APK'si olarak çıksın.
7. [DÜZELTME] Repo: iwillcodesomething/apk-rontgen, ÖZEL oluşturulur; görünürlük Ekrem'in kararı. Özel repolarda Actions bütçesi dolu; APK derlenemezse açık yapmak isteyip istemediğini sor, kendisi çevirir. Her sürüm dal + taslak PR; Ekrem'in açık onayı olmadan main'e birleştirme yok.
8. [DÜZELTME] Zararlı veya korsan APK ikili dosyaları (Pulsar TV dahil) ve zararlı örnek kümeleri ASLA repoya konmaz. Testler, bu APK'lerden çıkarılmış küçük ve zararsız fikstürlerle (manifest XML, imza bilgisi, string/adres listesi, sınıf adı listesi) çalışır. Gerçek APK yalnızca yerel/geçici olarak işlenir.

## Teknik çerçeve
- Kotlin + Jetpack Compose, Material 3, minSdk 26, targetSdk 36. Modüller: `core-analysis` (saf Kotlin/JVM, Android'siz test edilebilir), `rules`, `app`.
- APK okuma: PackageManager.getPackageArchiveInfo (izinler, bileşenler, imza) + kendi ZIP/AXML okuyucun veya uygun lisanslı bir kütüphane. DEX taraması için dexlib2 (BSD) değerlendir. [DÜZELTME] core-analysis Android'siz çalışacağı için imza/manifest okuma JVM tarafında da yapılabilmeli (ör. apksig — Apache-2.0 — değerlendir); PackageManager yalnızca app katmanında yardımcı.
- Kural motoru: kurallar kod içine gömülü değil, sürümlenmiş JSON kural setinde (assets/rules/*.json). Her kural: id, başlık, açıklama (TR), ağırlık, kanıt türü.
- Takipçi/SDK tespiti: Exodus Privacy tracker imza listesini lisansına uygunsa ÇEVRİMDIŞI göm, kaynağı belirt; uygun değilse kendi imza listeni oluştur.
- Girdi yolları: dosya seçici, Paylaş menüsü ("APK Röntgen ile incele"), indirilenler klasöründeki APK'ler, telefonda kurulu uygulamalar.
  - [DÜZELTME] İndirilenler taraması MANAGE_EXTERNAL_STORAGE ile değil, kullanıcının bir kez seçtiği klasöre SAF erişimiyle yapılır (Play politikası).
  - [DÜZELTME] Kurulu uygulamaları listelemek QUERY_ALL_PACKAGES gerektirir; Play'de kısıtlı izin. V5'te kullan, V10 öncesi Play beyanı/alternatifi KARARLAR.md'de karara bağla.

## Tespit edilecek başlıca kalıplar
- Tehlikeli izinler (SMS, rehber, konum, mikrofon, kamera, erişilebilirlik, cihaz yöneticisi, bildirim dinleme, REQUEST_INSTALL_PACKAGES, SYSTEM_ALERT_WINDOW).
- Uzaktan APK kurdurma / kendi kendini güncelleme modülü (APK indir + kurulum intent'i / PackageInstaller).
- Dinamik kod yükleme (DexClassLoader, InMemoryDexClassLoader), Runtime.exec, root/su kontrolü, yerel kütüphane (.so) varlığı.
- WebView riskleri: addJavascriptInterface + uzak içerik, dosya erişimi açık, cleartext trafik.
- İmza: debug sertifikası, imza şeması, bilinen sertifika değil.
- Manifest: debuggable=true, allowBackup, dışa açık bileşenler, networkSecurityConfig.
- Gömülü adresler: http (şifresiz), IP:port, Firebase veritabanı adresleri, bilinen kötü şöhretli/kaçak yayın alan adları.
- Takip/reklam SDK'ları ve reklam kimliği kullanımı.
- [DÜZELTME] Gizleme/paketleme işaretleri (aşırı karartılmış sınıf adları, bilinen packer imzaları) → "statik analiz kör nokta" uyarısı olarak raporlanır, tek başına zararlı sayılmaz.

## Referans test örneği
"Pulsar TV" (com.pulsartv.app.debug, 2.1.0) APK'si; analizinde en az şunları BULMALI:
debug imzası + debuggable=true; REQUEST_INSTALL_PACKAGES + AppUpdateManager.installApk (uzaktan APK kurdurma, güncelleme bilgisi Firebase/GitHub'dan); Firebase Analytics + Mixpanel + AD_ID; usesCleartextTraffic + http://node19.botkeep.cloud:61151; JS bridge'li WebView; kaçak yayın alan adları. SMS/rehber/konum/erişilebilirlik/dinamik kod yükleme BULMAMALI (yanlış pozitif olur). Bunu otomatik test olarak ekle.
[DÜZELTME] APK henüz Claude'da değil: Ekrem bu kanala dosya olarak ekleyecek. Gelene kadar V0–V1'i ilerlet; geldiğinde APK'den fikstür çıkar (kural 8) ve testi fikstür üzerinden yaz.

## Sürüm planı (V0 → V10, Play Store çıkışı V10 = 1.0.0)
- V0: İskelet, modüller, CI (GitHub Actions test APK), proje hafızası dosyaları.
- V1: Manifest + imza + izin analizi; ilk rapor ekranı.
- V2: DEX taraması, tehlikeli API kalıpları, gömülü adres çıkarımı.
- V3: Takipçi/SDK tespiti (çevrimdışı imza listesi).
- V4: Risk puanı modeli (ağırlıklar KARARLAR.md'de gerekçeli), sade Türkçe rapor, "ne yapmalısın" önerileri.
- V5: Paylaş menüsü, indirilenler taraması (SAF), kurulu uygulamaları tarama.
- V6: İzolasyon — tek dokunuşla iş profili kurulumu (managed provisioning ile profile owner olma, DevicePolicyManager; Shelter yaklaşımını referans al, GPL kod kopyalanacaksa lisans kararını önce Ekrem'e sor), dondur/sil. Samsung Güvenli Klasör varsa alternatif olarak göster. [DÜZELTME] İş profiline APK kurmak için REQUEST_INSTALL_PACKAGES gerekir; bu Play'de kısıtlı izin. V6 başında Play uyumunu araştır, gerekirse "Play sürümünde izolasyon = Güvenli Klasör/Shelter yönlendirmesi, tam izolasyon GitHub sürümünde" gibi bir öneriyle Ekrem'e sor.
- V7: Güncelleme farkı — kurulu uygulamanın yeni sürümü yeni izin/SDK/adres eklediyse uyar; tarama geçmişi.
- V8: Arayüz cilası, raporu PDF/görsel olarak paylaşma, İngilizce dil desteği.
- V9: Yanlış pozitif ayarı — popüler temiz uygulamalar ve bilinen zararlı örnek kümesiyle ölçüm; ölçüm tablosu docs/olcum.md'de. [DÜZELTME] Zararlı örnekler yalnızca hash/üstveri ve çıkarılmış fikstür olarak tutulur, ikili dosya repoya girmez; kaynakları lisans/kullanım şartlarıyla KARARLAR.md'ye yazılır.
- V10: Play Store hazırlığı (politika uyumu, kısıtlı izin beyanları, gizlilik metni, mağaza görselleri), kalıcı yayın imzası (anahtar repoya girmez), 1.0.0. Mağazaya yükleme ve yayın Ekrem'in adımı.
Her sürümün ayrıntılı planını docs/yol-haritasi/V0.md … V10.md olarak yaz, sonra V0'dan başla.

## Proje hafızası (zorunlu)
CLAUDE.md (kurallar + bağlam), docs/DURUM.md (şu an neredeyiz, sıradaki adım), docs/KARARLAR.md (tarihli kararlar ve gerekçeleri). Oturum uzarsa yeni oturumda "devam" yazılacak; bu dosyalardan kaldığın yerden devam et.

## Raporlama
Her sürüm sonunda kısa rapor: yapılanlar, test sonuçları (Pulsar TV testi dahil), bilinen sorunlar, açık kararlar (önerinle birlikte), test APK linki. Geri alınamaz veya lisans/yayın etkili kararlarda durup sor; diğerlerinde en makul seçimi yap ve KARARLAR.md'ye yaz. Süre sorulursa etiketli kaba tahmin ver.
