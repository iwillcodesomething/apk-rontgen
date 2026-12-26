# Galaxy S25+ ve Tab S10+ deneme listesi (V14 / 1.3.0)

## 2.7.0 için öncelikli 10 adım (yaklaşık 20 dakika; yalnız bunlar da yeterli)
Bilgisayarda sınanamayan, 2.1.0–2.7.0 değişikliklerinin telefonda doğrulanması gereken noktalar. Parantez içi: tam listedeki adım.
1. 2.7.0'ı mevcut sürümün üzerine kurun: kurulum hatasız mı, geçmiş ve korumalar duruyor mu?
2. (57–58) "Kurulu uygulamaları tara"yı başlatıp uygulamadan çıkın: bildirimde ilerleme var mı, sonunda "Tarama bitti" geliyor mu? Süre yaklaşık kaç dakika?
3. Tarama sonunda WhatsApp, banka uygulamanız ve en büyük oyununuz: hiçbiri "Yüksek" veya "Çok yüksek" değil mi? (Olan varsa adını yazmanız yeterli.)
4. (85) "+N parça" yazan bir uygulamanın raporu: başta "Ana APK + N parça birlikte incelendi" yazıyor mu?
5. (73–74) Bir rapordaki "Neden bu sonuç?" kartı: karar ve kanıtlar anlaşılır mı?
6. (75) Raporu PDF olarak paylaşın: PDF açılıyor mu, Türkçe karakterler doğru mu? (PDF yalnızca telefonda sınanabiliyor.)
7. (70–72) Sürüm sayfasından `apk-rontgen-kurallar-2.7.0.arpack` dosyasını içe aktarın: "Kural paketi N etkin" yazıyor mu? Aynı dosyayı ikinci kez seçince reddediliyor mu?
8. (77) APK Röntgen açıkken Play'den küçük bir uygulama kurun: bir dakika içinde bildirim geliyor mu?
9. (63, 80–81) Bir oyunu "İnternet kapalı" ile koruyun, telefonu yeniden başlatıp Shizuku'yu açın: internet yine kapalı mı?
10. (84) Tab S10+ yatayda bir rapor: iki bölmeli görünüyor mu?

## Önceki öncelikli 10 adım (1.2.0; 2.7.0 listesi yeterliyse atlanabilir)
Bunlar yalnızca telefonda doğrulanabilen ve sonraki sürümleri etkileyen noktalar. Tam liste aşağıda.
1. (57) Kurulu uygulamaları tarat, geri tuşuyla ana ekrana dön: "Tarama sürüyor" görünüyor mu?
2. (58) Uygulamadan çık: bildirimde ilerleme ve "Durdur" çalışıyor mu? Sonunda "Tarama bitti" bildirimi geliyor mu?
3. (59) Amazon, 1000Kitap, 112 Acil: puanlar Düşük–Orta mı?
4. (62) Shizuku kurulduktan sonra "Ana telefonda koruma"da Shizuku "hazır" mı?
5. (63) Bir oyunu koru, "İnternet kapalı": Wi-Fi ve mobil veride internete çıkamıyor mu?
6. (64) "İzinler kapalı": Ayarlar > Uygulamalar > İzinler'de kamera/konum "İzin verilmedi" mi?
7. (65) "Askıda": simge gri mi, APK Röntgen'deki "Aç" açıyor mu?
8. (66) "Korumayı kaldır" her şeyi geri alıyor mu?
9. (68) Yeniden başlat, Shizuku'yu başlat, APK Röntgen'i aç: internet yine kapalı mı?
10. (52) Genel: uygulama açılıyor, rapor ve PDF paylaşımı çalışıyor mu?

Bu liste, bu ortamda emülatör olmadığı için telefonda yapılacak denemeler içindir. Her adımın yanına ✓ / ✗ ve kısa not yazmanız yeterli.
Sorun çıkan adımda ekran görüntüsü çok yardımcı olur.

**Hangi APK?**
- GitHub sürümü (tam izolasyon): https://github.com/iwillcodesomething/apk-rontgen/releases/latest/download/apk-rontgen.apk
- Play sürümü (yönlendirmeli izolasyon): aynı sürümün sayfasındaki `apk-rontgen-1.3.0-play-test.apk`
- İkisi aynı paket adını kullanır; birini denedikten sonra diğerine geçerken önce kaldırın.

**Ön not:** Telefonda zaten bir iş profili (şirket hesabı, Shelter, Island vb.) varsa ikinci bir iş profili kurulamaz. Güvenli Klasör iş profili sayılmaz.

## A. Kurulum ve temel analiz (her iki sürüm)
1. APK'yi indirip kurun (tarayıcıya bir kez "bilinmeyen uygulama yükleme" izni gerekir). Uygulama açılıyor mu?
2. Ana ekranın altındaki sürüm "0.10.0" mı? Hakkında ve Lisanslar ekranları açılıyor mu?
3. "APK dosyası seç ve incele" ile İndirilenler'den bir APK seçin. Rapor açılıyor mu? Üstte puan, altında "Ne yapmalısın?" var mı?
4. Raporda "Puan nasıl hesaplandı?", takipçi bölümü, kod ve adresler, imza ve izin kartları açılıp kapanıyor mu?
5. Dosyalarım'da bir APK'ye uzun basın > Paylaş > "APK Röntgen ile incele". Rapor doğrudan açılıyor mu?
6. Ana ekran > "Birden çok APK seç": İndirilenler'den 2–3 APK seçin > "Hepsini tara". Her satıra puan rozeti geliyor mu, dokununca rapor açılıyor mu?
7. Ana ekran > "Bir klasördeki APK'leri tara": İndirilenler içindeki bir alt klasörü seçin (Android, İndirilenler'in kökünü seçtirmez). Uygulamayı kapatıp açınca klasör tekrar sorulmadan açılıyor mu?
8. Ana ekran > "Kurulu uygulamaları tara" > "Hepsini tara". Süre ne kadar sürdü (kaç uygulama)? Telefon ısınıyor veya uygulama kapanıyor mu?
9. Uçak modunu açıp 3. adımı tekrarlayın: analiz internetsiz de çalışıyor mu? (Uygulamanın internet izni yok.)

## B. Yalıtılmış alan kurulumu (her iki sürüm)
10. Ana ekran > "APK Röntgen alanı (yalıtılmış alan)" > "APK Röntgen alanını kur". Android'in iş profili kurulum ekranı geliyor mu? Adımları tamamlayın.
11. Kurulum bitince uygulama listesinde çanta işaretli ikinci bir APK Röntgen ve "İş" sekmesi görünüyor mu? Profil adı "APK Röntgen alanı" mı? (V6'dan kalan alanda eski ad kalabilir.)
12. Kişisel alandaki APK Röntgen > alan ekranı "APK Röntgen alanı hazır" diyor mu? "Alanı yönet" çanta işaretli kopyayı açıyor mu?

## C1. APK'yi yalıtılmış alana kurma — GitHub sürümü
13. Kişisel alanda bir APK inceleyin > raporun altında "Yalıtılmış alana gönder". Çanta işaretli "Yalıtılmış alana kurulum" ekranı açılıyor mu?
14. "Yalıtılmış alana kur": ilk seferde Android yalıtılmış alandaki APK Röntgen için "bilinmeyen uygulamaları yükle" izni istiyor mu? İzni verip geri dönün, tekrar dokunun.
15. Android'in "Yükle" onay ekranı geliyor mu? Kurulunca "… yalıtılmış alana kuruldu" mesajı çıkıyor mu?
16. Kurulan uygulama yalnızca "İş" sekmesinde mi görünüyor (kişisel alanda yok)?

## C2. APK'yi yalıtılmış alana kurma — Play sürümü
13p. 13. adımı tekrarlayın. Ekran "İndirilenler klasörüne kaydedildi" diyor mu?
14p. "İndirilenler'i aç" çanta işaretli Dosyalar'ı açıyor mu? "APK Röntgen" klasöründe APK var mı?
15p. APK'ye dokunun; Android Dosyalar için izin isteyip ardından "Yükle" ekranını gösteriyor mu? Uygulama yalnızca "İş" sekmesinde mi?

## D. Yönetim ve geri alma (her iki sürüm)
17. Çanta işaretli APK Röntgen > Yalıtılmış alan: kurulan uygulama listede mi? "Dondur" sonrası simgesi kayboluyor mu? "Çöz" ile geri geliyor mu?
18. "Kaldır": Android kaldırma onayı geliyor mu, uygulama siliniyor mu?
19. "Yalıtılmış alanı tamamen sil" > "Sil": İş sekmesi ve çanta işaretli uygulamalar tamamen kayboluyor mu? Kişisel alandaki her şey yerinde mi?
20. Kişisel alandaki APK Röntgen > Yalıtılmış alan: tekrar "henüz yok" diyor ve yeniden kurmaya izin veriyor mu?

## E. Güvenli Klasör (Samsung)
21. (V7'de değişti) Güvenli Klasör kartı yalnızca APK Röntgen alanı kurulamıyorsa görünür. Alan kuruluyken görünmemeli.

## F. Pulsar TV
22. Pulsar TV APK'sini (indirilen dosya) APK Röntgen ile inceleyin. Puan ve bulgular nedir? Beklenen: debug imzası, debuggable, kendini güncelleme (REQUEST_INSTALL_PACKAGES + APK kurma), Firebase Analytics + Mixpanel + reklam kimliği, şifresiz http adresi (node19.botkeep.cloud:61151), JavaScript köprülü WebView, kaçak yayın kalıpları. SMS/rehber/konum/erişilebilirlik/dinamik kod yükleme ÇIKMAMALI.

## G. V7: alanda koruma (her iki sürüm)
23. Alan kurulmuşken: çanta işaretli APK Röntgen > Alan ekranında "Alan geneli koruma" kartı var mı? "Her zaman açık kısıtlar" listesinde kopyala-yapıştır, paylaşım, hesap, SMS, arama satırları görünüyor mu?
24. Kişisel alanda bir yazı kopyalayıp alandaki bir uygulamaya yapıştırmayı deneyin: yapıştırma engelleniyor mu?
25. Kişisel alanda yüksek riskli bir APK'yi inceleyin > "Yalıtılmış alanda dene" kartında engellenecek izinler işaretli mi, "İnternetsiz çalıştır" işaretli mi? Gönderin.
26. Aktarım ekranı açılıyor mu? (Paylaşım kısıtı APK Röntgen'in aktarımını engellememeli; engellerse en önemli hata budur, hemen yazın.)
27. Kurulumdan sonra: Android bir kez VPN onayı istedi mi? Bildirim çubuğunda anahtar simgesi görünüyor mu?
28. Kurulan uygulamayı açın: internet gerektiren bir şey yüklemeye çalışınca bağlantı yok gibi davranıyor mu? Kişisel alandaki uygulamaların interneti etkilenmiyor mu?
29. Alan ekranında o uygulamada "İnternetsiz çalıştır" kapatınca internet geri geliyor mu?
30. "İzinler" > engellenen izin (ör. kamera veya konum) açık mı? Uygulama o izni isteyince Android reddediyor mu?
31. "Başka uygulama kurmayı engelle" açıkken (GitHub'da varsayılan) alandaki bir uygulamadan APK kurmayı deneyin: engelleniyor mu? APK Röntgen'in kendi kurulumu yine de çalışıyor mu?
32. "Ekran görüntüsünü engelle" ve "Kamerayı kapat" anahtarları çalışıyor mu?
33. Kişisel alandaki APK Röntgen > alan ekranında alandaki uygulamalar listeleniyor ve "Aç" ile açılıyor mu (İş sekmesine girmeden)?

## H. V7: temizlenmiş kopya (yalnızca GitHub sürümü)
34. Raporun altında "Daha güvenli bir kopya" > "Temizlenmiş kopya hazırla". Değişiklik listesi, her birinin nedeni ve olası etkisi görünüyor mu?
35. "Kopyayı hazırla ve yeniden tara": önce/sonra puanı ve yapılan değişiklikler çıkıyor mu? Ne kadar sürdü?
36. "Yalıtılmış alana gönder (önerilen)": kopya alana kuruluyor mu? (Orijinal aynı alanda yüklüyse önce onu kaldırın; imzalar farklı.)
37. Kopya açılıyor mu, temel işlevi çalışıyor mu? Hangi özellikler bozuldu? (Beklenen: bazı uygulamalar çalışmayabilir; bu bilgi önemli.)
38. Play sürümünde bu kartta yalnızca "yalnızca GitHub sürümünde" notu görünüyor mu?

## I. Tablet (Galaxy Tab S10+)
39. Uygulamayı tablete kurun; ana ekran ortalanmış ve okunaklı mı? Yatay çevirince bozulma var mı?
40. "Birden çok APK seç" veya "Kurulu uygulamaları tara" > tarayın > bir satıra dokunun: rapor sağ bölmede açılıyor mu? "Tam ekranda aç" çalışıyor mu?
41. Alan kurulumu tablette de çalışıyor mu (B bölümü)? Tablette zaten bir iş profili varsa ekran bunu açıkça söylüyor mu?
42. Tablette G ve H bölümlerinden en az 25, 27, 28 ve 34. adımları deneyin.

## J. V8: geçmiş ve sürüm farkı
43. Bir APK'yi inceleyin, sonra aynı uygulamanın başka bir sürümünü (eski veya yeni) inceleyin. Raporda puanın altında "Önceki taramaya göre" kartı çıkıyor mu? Yeni izinler ve adresler doğru mu?
44. Aynı dosyayı ikinci kez incelediğinizde kart çıkmamalı (değişiklik yok). Doğru mu?
45. Ana ekran > "Tarama geçmişi": paketler listeleniyor mu? Birine dokunup iki tarama seçince fark kartı geliyor mu?
46. "Kurulu uygulamaları tara" ile birkaç uygulamayı tarayın; Play Store'dan biri güncellendikten sonra APK Röntgen'i açın. Ana ekranda "N uygulama son taramadan sonra güncellendi" yazıyor mu? "Güncellenenleri tara" çalışıyor mu?
47. "Bu uygulamanın geçmişini sil" ve "Tüm geçmişi sil" çalışıyor mu?

## K. V9: paylaşım ve İngilizce
48. Bir raporun üstündeki "PDF paylaş": paylaşım menüsü açılıyor mu? PDF'i WhatsApp'a veya Dosyalar'a kaydedip açın; bulgular, kanıtlar ve "Bu raporun sınırları" bölümü tam mı, sayfalar düzgün mü?
49. "Metin paylaş" aynı içeriği düz metin olarak veriyor mu?
50. Telefonun dilini geçici olarak İngilizce yapın (Ayarlar > Genel yönetim > Dil). APK Röntgen'i açıp bir APK inceleyin: ekranlar ve rapor İngilizce mi? Türkçe kalan bir yazı görürseniz ekran görüntüsü atın. Sonra dili Türkçe'ye geri alın.

## L. V10: ölçüm katkısı (isteğe bağlı, 2 dakika)
51. "Kurulu uygulamaları tara" > "Hepsini tara" bitince "Ölçüm için dışa aktar" > dosyayı kanala gönderin. Bu, puanın gerçek uygulamalarda yanlış alarm verip vermediğini ölçmek ve ayarlamak için kullanılır. Dosyada uygulama adları, sürümleri, izinleri ve bulgular var; kişisel veri yok, repoya girmez.

## M. V11: 1.0.0 yayın adayı (önce bunu deneyin, 5 dakika)
1.0.0 küçültülmüş (R8) ilk derleme: APK 9,5 MB'tan yaklaşık 2 MB'a indi. Küçültme bazen yalnızca cihazda görülen çökmelere yol açar; bu yüzden temel akışlar:
52. Uygulama açılıyor mu? Bir APK seçip inceleyin: rapor, bulgu kanıtları ve "Lisanslar" ekranı açılıyor mu?
53. "Kurulu uygulamaları tara" > "Hepsini tara" sonuna kadar çökmeden bitiyor mu?
54. Geçmiş ekranı ve bir raporu "PDF paylaş" çalışıyor mu?
55. GitHub sürümü: bir APK için "Temizlenmiş kopya" oluşturulup kurulabiliyor mu? Yalıtılmış alanda "İnternetsiz çalıştır" hâlâ görünüyor mu?
56. Play sürümü: yalıtılmış alanda ve "Yalıtılmış alanda dene" kartında "İnternetsiz çalıştır" **görünmemeli** (yalnızca GitHub sürümünde).

## N. V12 (1.1.0): arka planda tarama ve yeni puan (önce bunu deneyin, 5 dakika)
57. "Kurulu uygulamaları tara" > "Hepsini tara". Bildirim izni sorulursa izin verin. Tarama sürerken geri tuşuyla ana ekrana dönün: üstte "Tarama sürüyor: x/y · göster" görünüyor mu?
58. Uygulamadan çıkın (ana ekrana gidin). Bildirimde ilerleme artıyor mu? Bildirimdeki "Durdur" taramayı kesiyor mu? Yeniden başlatıp bitmesini bekleyin: "Tarama bitti" bildirimi geliyor mu?
59. Amazon, 1000Kitap ve 112 Acil yeniden: puanlar Düşük–Orta mı? Raporda "Zararlı yazılım belirtileri" ve ayrı "Gizlilik notları" bölümleri var mı? En üstte "Kurulum kaynağı: Google Play Store. Bu bilgi puanı etkilemez." satırı görünüyor mu?
60. Bu üç uygulamada "kurmayın", "yalıtılmış alana kurun" veya "internetsiz çalıştır" önerisi çıkmamalı; koruma seçenekleri yalnızca "Koruma seçeneklerini göster" düğmesiyle açılmalı.
61. Uygulamayı tamamen kapatıp yeniden açın, "Kurulu uygulamaları tara": önceki taranmış uygulamalar "tarandı" olarak geliyor mu? Birine dokununca yeniden taranıp rapor açılıyor mu?

## O. V13 (1.2.0): ana telefonda koruma, ikinci profil yok (10 dakika, bir kez)
Shizuku kurulumu (bir kez):
1. Play Store'dan "Shizuku" uygulamasını kurun (APK Röntgen > Ana telefonda koruma ekranındaki düğme de açar).
2. Ayarlar > Telefon hakkında > Yazılım bilgileri > "Yapım numarası"na 7 kez dokunun (Geliştirici seçenekleri açılır).
3. Ayarlar > Geliştirici seçenekleri > "Kablosuz hata ayıklama"yı açın (Wi-Fi'ye bağlı olmalısınız).
4. Shizuku'yu açın > "Kablosuz hata ayıklama ile başlat" > "Eşleştirme" > bildirimi açık tutup Geliştirici seçenekleri > Kablosuz hata ayıklama > "Eşleştirme koduyla cihaz eşleştir"e dokunun, çıkan kodu Shizuku bildirimine yazın. Sonra Shizuku'da "Başlat".
5. APK Röntgen > "Ana telefonda koruma" > "APK Röntgen'e Shizuku izni ver" > İzin ver.
Telefon yeniden başlayınca yalnızca 3 ve 4'ün "Başlat" kısmını tekrarlayın.

62. "Ana telefonda koruma" ekranında Shizuku "hazır" görünüyor mu?
63. "Kurulu bir uygulamayı koru" ile önemsiz bir uygulama seçin (ör. bir oyun). "İnternet kapalı" açıkken uygulama internete çıkamıyor mu (Wi-Fi ve mobil veride)?
64. "İzinler kapalı" sonrası Ayarlar > Uygulamalar > o uygulama > İzinler: kamera, konum vb. "İzin verilmedi" mi? Uygulama izin isteyince Android yeniden sormadan reddediyor mu?
65. "Askıda" açınca uygulama simgesi gri mi, açılmıyor mu? APK Röntgen'deki "Aç" onu açıyor mu?
66. "Korumayı kaldır" sonrası her şey eski hâline dönüyor mu?
67. Bir APK dosyası seçip raporda "Kur ve koru": kurulum onayından sonra uygulama ilk açılışta internetsiz ve izinsiz mi?
68. Telefonu yeniden başlatın, Shizuku'yu başlatın, APK Röntgen'i açın: korunan uygulamanın interneti yine kapalı mı?
69. Shizuku kapalıyken "İnternet kapalı": Android VPN onayı soruyor mu, onaydan sonra internet kesiliyor mu?

## P. V18 (1.7.0): kural paketi (3 dakika)
70. Sürüm sayfasından `apk-rontgen-kurallar-1.7.0.arpack` dosyasını indirin. APK Röntgen > Hakkında ve gizlilik > "Kural paketini dosyadan içe aktar" > dosyayı seçin: "Kural paketi N etkin" yazıyor mu?
71. Bir APK inceleyin: raporda kural sürümünün yanında "paket N" görünüyor mu?
72. "Yerleşik kurallara dön" ile geri dönülüyor mu?

## R. V19 (1.8.0): açıklanabilir rapor (2 dakika)
73. Herhangi bir uygulamayı inceleyin: puanın hemen altında "Neden bu sonuç?" kartı var mı, karar cümlesi anlaşılır mı?
74. Karta dokunun: her gerekçenin altında kanıtlar (ör. "Manifest izni: …", "Koddaki sınıf/yöntem: …") açılıyor mu?
75. Raporu metin veya PDF olarak paylaşın: en üstte "Karar ve gerekçesi" bölümü var mı?

## S. V17 (1.9.0): kurulumda otomatik tarama (5 dakika)
76. 1.9.0'ı kurup APK Röntgen'i bir kez açın. Hakkında ekranında "Yeni uygulamaları otomatik tara" açık mı? (Bildirim izni sorulursa izin verin.)
77. APK Röntgen açıkken Play'den küçük bir uygulama kurun: bir dakika içinde "Zararlı belirtisi yok: …" sessiz bildirimi geliyor mu?
78. APK Röntgen'i kapatın, bir uygulamayı güncelleyin; 15–30 dakika içinde bildirim geliyor mu? Bildirime dokununca rapor açılıyor mu?
79. Telefonu yeniden başlatın, bir uygulama kurun: bildirim yine geliyor mu?

## T. V20 (1.10.0): koruma iyileştirmeleri ve tablet (5 dakika)
80. Bir uygulamayı internet korumasıyla koruyun, telefonu yeniden başlatın: "Shizuku'yu başlatın, korumalar bekliyor" bildirimi geliyor mu?
81. Shizuku'yu başlatıp APK Röntgen'i açın: bildirim kalkıyor mu, korunan uygulamanın interneti yine kapalı mı?
82. Koruma ekranında "Tüm korumaları kaldır" > onay, sonra "Toplu kaldırmayı geri al": korumalar geri geliyor mu?
83. İki uygulamayı kutularla seçip "Seçilenleri askıya al": ikisi de askıya alınıyor mu?
84. Tab S10+ yatayda bir rapor ve koruma ekranı açın: iki bölmeli görünüyor mu, okunuyor mu?

## U. V24 (2.3.0): parça APK ve paketler (3 dakika)
85. "Kurulu uygulamaları tara" listesinde "+N parça" yazan bir uygulamayı açın: raporun başında "Ana APK + N parça birlikte incelendi" yazıyor mu?
86. Elinizde bir .apks veya .xapk dosyası varsa "APK seç" ile açın: rapor geliyor mu?

## Geri bildirim
Sonuçları kanala yazmanız yeterli (ör. "10 ✗: kurulum ekranında 'kuruluş yöneticisi' hatası"). Kanala eklenen Pulsar TV APK'si repoya girmez; yalnızca zararsız fikstür çıkarılır.
