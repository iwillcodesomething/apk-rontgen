# Ölçüm uygulamaları (yanlış alarm kümesi)

Gerçek, yaygın SDK'larla (Firebase, Play Services, AdMob, AppsFlyer, Facebook, OkHttp, CameraX, RootBeer…) derlenen
14 meşru örnek uygulama (V25: arama uygulaması, kripto cüzdan, NFC kimlik okuyucu; V27: reklamlı e-kitap okuyucu). Amaç: bu ortamdan F-Droid ve üçüncü taraf APK'lara erişim kapalı olduğu için, kategori
bazında tipik meşru uygulamaların kod ve izin yapısını gerçek kütüphane koduyla üretmek ve APK Röntgen'in yanlış
alarm oranını ölçmek. Uç noktalar sahte (ornek.org); uygulamalar dağıtılmaz.

Derleme (ana projeden bağımsız):
```
keytool -genkeypair -keystore /tmp/olcum.jks -storepass olcum1 -keypass olcum1 -alias olcum -keyalg RSA -keysize 3072 -validity 3650 -dname "CN=Olcum"
OLCUM_KEYSTORE=/tmp/olcum.jks ../gradlew -p . assembleRelease
../gradlew -p .. :rules:fixture --args="<apk-klasörü> fixtures/olcum-sdk --etiket CLEAN --kaynak olcum-uygulamalari"
```
Beklenen etiketler: `beklenen.json` (ebeveyn denetimi ve uygulama deposu tasarımı gereği RISKY).
