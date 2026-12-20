# Test imzası

`test-imza.p12` YALNIZCA test APK'leri içindir (CI ve yerel derleme aynı anahtarı kullanır, böylece
yeni test APK'si eskisinin üstüne kurulabilir).

- Parola: `apkrontgen-test` (gizli değildir; bu anahtar gizli sayılmaz).
- Play Store / kalıcı yayın anahtarı bu repoya ASLA girmez (V10).
- Neden repoda: bkz. docs/KARARLAR.md (2026-12-20, "Test imzası").

## Repo açık: rotasyon
Repo herkese açık olduğu için bu anahtar artık gizli değil. CI, `APK_RONTGEN_KEYSTORE_B64`,
`APK_RONTGEN_KEYSTORE_PASSWORD`, `APK_RONTGEN_KEY_ALIAS` sırları tanımlanınca otomatik olarak gizli anahtara geçer.
Ayrıntı ve karar durumu: docs/KARARLAR.md.
