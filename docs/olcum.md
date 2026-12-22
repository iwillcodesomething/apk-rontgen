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
