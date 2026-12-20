# Test imzası

`test-imza.p12` YALNIZCA test APK'leri içindir (CI ve yerel derleme aynı anahtarı kullanır, böylece
yeni test APK'si eskisinin üstüne kurulabilir).

- Parola: `apkrontgen-test` (gizli değildir; bu anahtar gizli sayılmaz).
- Play Store / kalıcı yayın anahtarı bu repoya ASLA girmez (V10).
- Neden repoda: bkz. docs/KARARLAR.md (2026-12-20, "Test imzası").
