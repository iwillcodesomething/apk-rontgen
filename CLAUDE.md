# APK Röntgen — ajan için kurallar ve bağlam

Yeni oturumda "devam" yazılırsa: önce `docs/DURUM.md`, sonra `docs/KARARLAR.md`, sonra ilgili `docs/yol-haritasi/VN.md`.
Asıl görev tanımı: `docs/GOREV.md` (Ekrem'in istemi).

## Değişmez kurallar
1. Harici API YOK. Uygulama INTERNET izni almaz (`tools/izin-kontrol.sh` CI'da denetler).
2. Takip, analitik, reklam SDK'sı YOK.
3. Rapor asla "kesin güvenli" demez; statik analizin sınırları her raporda yazar.
4. Her bulgu kanıtlıdır (izin / sınıf / string / adres / sertifika).
5. Her açık kaynak bileşenin lisansı `docs/KARARLAR.md` tablosunda ve `app/src/main/assets/licenses.json`'da (Lisanslar ekranı).
6. Her sürüm ve ara düzeltme: CI'da imzalı test APK'si (`apk-rontgen-<sürüm>-test.apk`).
7. Her sürüm kendi dalında + taslak PR. Ekrem'in açık onayı olmadan main'e birleştirme YOK.
8. Zararlı/korsan APK ikilileri (Pulsar TV dahil) ve zararlı örnek kümeleri ASLA repoya girmez.
   Testler yalnızca çıkarılmış zararsız fikstürlerle (`fixtures/`) çalışır.
9. Lisans/yayın etkili veya geri alınamaz kararlarda dur, önerinle Ekrem'e sor. Diğerlerinde makul seçimi yap, KARARLAR.md'ye yaz.

## Mimari
- `core-analysis` (saf Kotlin/JVM): APK → `ApkFacts` çıkarıcıları (ZIP, AXML, ARSC, imza, ileride DEX).
- `cleaner` (saf Kotlin/JVM, yalnızca GitHub sürümü): temizlenmiş kopya — AXML yazıcı (core'da), manifest temizliği, derin DEX etkisizleştirme (dexlib2), apksig ile yeniden imza. `./gradlew :cleaner:clean-apk --args="<apk> <klasör> <p12> <parola>"` yerel deneme.
- `rules` (saf Kotlin/JVM): JSON kural seti (`rules/data/rules/*.json`, uygulamada `assets/rules/`) + kural motoru: `ApkFacts` → bulgular.
- `app` (Android, Compose/M3): girdi yolları, rapor ekranları, izolasyon.
- Fikstür = serileştirilmiş `ApkFacts` JSON'u; gerçek APK'ler yalnızca yerelde/geçici işlenir.

## Sürümleme
VN → `0.N.k` (`gradle.properties` → `apkRontgen.versionName`). versionCode = ana*10000 + N*100 + k.

## Komutlar
- `./gradlew test assembleGithubRelease assemblePlayRelease` — testler + test imzalı APK'ler (`app/build/outputs/apk/<çeşit>/release/`).
  Çeşitler: `github` (tam izolasyon) ve `play` (kısıtlı izin yok). Bkz. KARARLAR.md.
- `tools/izin-kontrol.sh <apk> [play]` — yasak izin denetimi (play: kurma izni de yasak).

## Dil
Kod tanımlayıcıları İngilizce, kullanıcıya görünen metinler ve belgeler Türkçe.
- `./gradlew :rules:measure --args="fixtures/sentetik fixtures/olcum --labels fixtures/olcum/etiketler.json"` — V10 yanlış pozitif ölçümü (cihaz dışa aktarımı .jsonl de alır; --labels birden çok kez verilebilir).
- `./gradlew :rules:fixture --args="<apk-klasörü> <çıktı> --etiket MALICIOUS"` — V11: APK'lerden yalnız `<sha256>.facts.json` fikstürü (ikili kopyalanmaz).
- `./gradlew :core-analysis:extractFixture --args="<apk> <klasör> <ad>"` — APK'den fikstür (ApkFacts JSON + manifest XML).
- `./gradlew :rules:report --args="<apk|facts.json>"` — konsol raporu.
- `tools/fixtures/olustur.sh` — sentetik test APK'lerini yeniden üretir (ANDROID_HOME gerekir).

## Test APK linki
En güncel: https://github.com/iwillcodesomething/apk-rontgen/releases/latest/download/apk-rontgen.apk
(Sürüm dallarına push → CI → GitHub Releases `test-<sürüm>`.)
