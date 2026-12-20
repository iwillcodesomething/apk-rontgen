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
- Sınır: bu anahtar gizli sayılmaz; repo açık yapılırsa herkes görebilir. Yalnızca test sürümleri içindir.
  Kalıcı yayın (Play) anahtarı repoya asla girmez (V10). İstenirse Ekrem test anahtarını GitHub Secrets'a taşıyabilir.

## 2026-12-20 — İnternet izni denetimi
- Manifestte INTERNET ve ACCESS_NETWORK_STATE `tools:node="remove"` ile silinir (bağımlılıklar eklemeye çalışırsa da).
- CI her derlemede `tools/izin-kontrol.sh` ile APK izinlerini denetler; INTERNET / AD_ID görürse başarısız olur.
- Yedekleme kapalı (`allowBackup=false`, data extraction rules her şeyi hariç tutar): tarama geçmişi cihaz dışına çıkmaz.

## 2026-12-20 — Gezinme
- V0'da kütüphanesiz basit ekran durumu (`AppRoot`). Ekran sayısı artarsa Navigation Compose (Apache-2.0) değerlendirilir.

## Lisans envanteri
| Bileşen | Sürüm | Lisans | Nerede | Not |
|---|---|---|---|---|
| Kotlin stdlib | 2.2.21 | Apache-2.0 | tüm modüller | |
| kotlinx.serialization-json | 1.9.0 | Apache-2.0 | core-analysis, rules, app | |
| AndroidX core/activity/lifecycle | 1.17 / 1.11 / 2.9 | Apache-2.0 | app | |
| Jetpack Compose + Material 3 (BOM 2025.10.01) | — | Apache-2.0 | app | |
| JUnit 4 | 4.13.2 | EPL-1.0 | yalnızca testler | APK'ye girmez |
