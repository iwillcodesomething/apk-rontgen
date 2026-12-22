# İmza anahtarları (V11)

İki anahtar var, ikisi de **yalnızca Ekrem'de ve GitHub Secrets'ta** durur; repoya asla girmez.

| Anahtar | Ne için | GitHub sırları |
|---|---|---|
| Test anahtarı | Her sürümdeki test APK'leri (sabit link) | `APK_RONTGEN_KEYSTORE_B64`, `APK_RONTGEN_KEYSTORE_PASSWORD`, `APK_RONTGEN_KEY_ALIAS` |
| Yükleme (upload) anahtarı | Play Store'a giden AAB. Play App Signing açılır; asıl uygulama imzasını Google saklar | `APK_RONTGEN_UPLOAD_KEYSTORE_B64`, `APK_RONTGEN_UPLOAD_KEYSTORE_PASSWORD`, `APK_RONTGEN_UPLOAD_KEY_ALIAS` |

Sırlar tanımlı değilse CI eskisi gibi repodaki test anahtarını kullanır ve Play AAB'si üretmez.

## Telefonda (Termux) bir kerelik kurulum

Termux yoksa: F-Droid'den veya GitHub'dan Termux'u kurun (Play Store sürümü eski). Komutları sırayla yapıştırın.

```sh
pkg update -y && pkg install -y openjdk-21 gh
gh auth login
```
`gh auth login` sorularında: GitHub.com → HTTPS → "Login with a web browser". Ekranda çıkan kodu tarayıcıda girip iwillcodesomething hesabıyla onaylayın.

### 1) Gizli test anahtarı

```sh
cd ~ && R=iwillcodesomething/apk-rontgen
TP=$(head -c 32 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24)
keytool -genkeypair -keystore apkrontgen-test.p12 -storetype PKCS12 -alias apkrontgen-test -keyalg RSA -keysize 3072 -validity 3650 -storepass "$TP" -keypass "$TP" -dname "CN=APK Rontgen Test, O=APK Rontgen, C=TR"
base64 -w0 apkrontgen-test.p12 | gh secret set APK_RONTGEN_KEYSTORE_B64 -R $R
printf %s "$TP" | gh secret set APK_RONTGEN_KEYSTORE_PASSWORD -R $R
printf %s apkrontgen-test | gh secret set APK_RONTGEN_KEY_ALIAS -R $R
gh secret list -R $R
rm apkrontgen-test.p12; unset TP
```
Test anahtarı yedek gerektirmez: kaybolursa aynı komutlarla yenisi yapılır (tek bedeli bir kez kaldırıp yeniden kurmak).

### 2) Kalıcı yükleme anahtarı (Play)

```sh
cd ~ && R=iwillcodesomething/apk-rontgen
YP=$(head -c 32 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 28)
keytool -genkeypair -keystore apkrontgen-yukleme.p12 -storetype PKCS12 -alias apkrontgen-yukleme -keyalg RSA -keysize 4096 -validity 10000 -storepass "$YP" -keypass "$YP" -dname "CN=APK Rontgen, O=APK Rontgen, C=TR"
base64 -w0 apkrontgen-yukleme.p12 | gh secret set APK_RONTGEN_UPLOAD_KEYSTORE_B64 -R $R
printf %s "$YP" | gh secret set APK_RONTGEN_UPLOAD_KEYSTORE_PASSWORD -R $R
printf %s apkrontgen-yukleme | gh secret set APK_RONTGEN_UPLOAD_KEY_ALIAS -R $R
echo "PAROLA: $YP"
```
**Silmeden önce yedekleyin:** `apkrontgen-yukleme.p12` dosyasını ve ekrana yazılan parolayı bir parola yöneticisine
(ör. Google Parola Yöneticisi notu veya Bitwarden eki) veya bir USB belleğe koyun. Sonra:
```sh
termux-setup-storage   # yedeği Downloads'a kopyalamak için bir kez izin ister
cp apkrontgen-yukleme.p12 ~/storage/downloads/   # buradan parola yöneticisine/USB'ye taşıyın, sonra Downloads'tan silin
rm apkrontgen-yukleme.p12; unset YP
```
Play App Signing açık olduğu için yükleme anahtarı kaybolursa Play Console'dan sıfırlama istenebilir; yine de yedek şart.

## Anahtar değişince telefonda bir kez yapılacak
Yeni test anahtarıyla imzalanan APK eskisinin üzerine kurulamaz (Android imza değişimine izin vermez). Sırayla:
1. APK Röntgen > APK Röntgen alanı > Alanı yönet > "Yalıtılmış alanı tamamen sil" (alandaki uygulamalar silinir).
2. Kişisel alandaki APK Röntgen'i kaldırın.
3. Sabit linkten yeni APK'yi kurun.


## Kural paketi anahtarı (V18, isteğe bağlı)
Kural paketleri (`.arpack`) bu anahtarla imzalanır; uygulama yalnızca bu anahtarla imzalı paketi kabul eder.
Sır tanımlı değilken CI repodaki **test** anahtarını kullanır (herkese açık; yalnızca deneme için).

Termux'ta (bir kez, yaklaşık 2 dakika):
```
pkg install -y openssl-tool gh
openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out kural.pem
gh secret set APK_RONTGEN_RULEPACK_KEY -R iwillcodesomething/apk-rontgen < kural.pem
termux-setup-storage && cp kural.pem ~/storage/downloads/apk-rontgen-kural-anahtari.pem
rm kural.pem
```
İndirilenler'e kopyalanan dosyayı parola yöneticisine veya USB belleğe yedekleyip telefondan silin.
Sır eklendikten sonraki APK'ler yalnızca bu anahtarla imzalı paketleri kabul eder (test anahtarlı paketler reddedilir).
