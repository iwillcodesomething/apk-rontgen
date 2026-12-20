# Galaxy S25+ deneme listesi (V6 / 0.6.0)

Bu liste, bu ortamda emülatör olmadığı için telefonda yapılacak denemeler içindir. Her adımın yanına ✓ / ✗ ve kısa not yazmanız yeterli.
Sorun çıkan adımda ekran görüntüsü çok yardımcı olur.

**Hangi APK?**
- GitHub sürümü (tam izolasyon): https://github.com/iwillcodesomething/apk-rontgen/releases/latest/download/apk-rontgen.apk
- Play sürümü (yönlendirmeli izolasyon): aynı sürümün sayfasındaki `apk-rontgen-0.6.0-play-test.apk`
- İkisi aynı paket adını kullanır; birini denedikten sonra diğerine geçerken önce kaldırın.

**Ön not:** Telefonda zaten bir iş profili (şirket hesabı, Shelter, Island vb.) varsa ikinci bir iş profili kurulamaz. Güvenli Klasör iş profili sayılmaz.

## A. Kurulum ve temel analiz (her iki sürüm)
1. APK'yi indirip kurun (tarayıcıya bir kez "bilinmeyen uygulama yükleme" izni gerekir). Uygulama açılıyor mu?
2. Ana ekranın altındaki sürüm "0.6.0" mı? Hakkında ve Lisanslar ekranları açılıyor mu?
3. "APK dosyası seç ve incele" ile İndirilenler'den bir APK seçin. Rapor açılıyor mu? Üstte puan, altında "Ne yapmalısın?" var mı?
4. Raporda "Puan nasıl hesaplandı?", takipçi bölümü, kod ve adresler, imza ve izin kartları açılıp kapanıyor mu?
5. Dosyalarım'da bir APK'ye uzun basın > Paylaş > "APK Röntgen ile incele". Rapor doğrudan açılıyor mu?
6. Ana ekran > "Birden çok APK seç": İndirilenler'den 2–3 APK seçin > "Hepsini tara". Her satıra puan rozeti geliyor mu, dokununca rapor açılıyor mu?
7. Ana ekran > "Bir klasördeki APK'leri tara": İndirilenler içindeki bir alt klasörü seçin (Android, İndirilenler'in kökünü seçtirmez). Uygulamayı kapatıp açınca klasör tekrar sorulmadan açılıyor mu?
8. Ana ekran > "Kurulu uygulamaları tara" > "Hepsini tara". Süre ne kadar sürdü (kaç uygulama)? Telefon ısınıyor veya uygulama kapanıyor mu?
9. Uçak modunu açıp 3. adımı tekrarlayın: analiz internetsiz de çalışıyor mu? (Uygulamanın internet izni yok.)

## B. Yalıtılmış alan kurulumu (her iki sürüm)
10. Ana ekran > "Yalıtılmış alan (iş profili)" > "Yalıtılmış alanı kur". Android'in iş profili kurulum ekranı geliyor mu? Adımları tamamlayın.
11. Kurulum bitince uygulama listesinde çanta işaretli ikinci bir APK Röntgen ve "İş" sekmesi görünüyor mu? Profil adı "APK Röntgen yalıtılmış alan" mı?
12. Kişisel alandaki APK Röntgen > Yalıtılmış alan ekranı artık "Yalıtılmış alan hazır" diyor mu? "Yalıtılmış alanı yönet" çanta işaretli kopyayı açıyor mu?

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
21. Güvenli Klasör kuruluysa Yalıtılmış alan ekranında "Alternatif: Samsung Güvenli Klasör" kartı görünüyor mu? "Güvenli Klasör'ü aç" çalışıyor mu?

## F. Pulsar TV
22. Pulsar TV APK'sini (indirilen dosya) APK Röntgen ile inceleyin. Puan ve bulgular nedir? Beklenen: debug imzası, debuggable, kendini güncelleme (REQUEST_INSTALL_PACKAGES + APK kurma), Firebase Analytics + Mixpanel + reklam kimliği, şifresiz http adresi (node19.botkeep.cloud:61151), JavaScript köprülü WebView, kaçak yayın kalıpları. SMS/rehber/konum/erişilebilirlik/dinamik kod yükleme ÇIKMAMALI.

## Geri bildirim
Sonuçları kanala yazmanız yeterli (ör. "10 ✗: kurulum ekranında 'kuruluş yöneticisi' hatası"). Kanala eklenen Pulsar TV APK'si repoya girmez; yalnızca zararsız fikstür çıkarılır.
