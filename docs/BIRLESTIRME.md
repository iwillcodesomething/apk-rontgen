# main'e birleştirme planı

**Durum (2026-12-22):** main yalnızca V0 öncesi başlangıcı içeriyor. Tüm sürümler zincirleme taslak PR'larda; her PR bir öncekinin dalına dayanıyor.

| PR | Dal | Taban | Sürüm |
|---|---|---|---|
| #1 | v0-iskelet | main | 0.0.1 |
| #2 | v1-manifest-imza | v0-iskelet | 0.1.0 |
| #3 | v2-dex | v1-manifest-imza | 0.2.0 |
| #4 | v3-takipci | v2-dex | 0.3.0 |
| #5 | v4-puan | v3-takipci | 0.4.0 |
| #6 | v5-girdiler | v4-puan | 0.5.0 |
| #7 | v6-izolasyon | v5-girdiler | 0.6.0 |
| #8 | v7-temizleme | v6-izolasyon | 0.7.0 |
| #9 | v8-gecmis | v7-temizleme | 0.8.0 |
| #10 | v9-arayuz | v8-gecmis | 0.9.0 |
| #11 | v10-olcum | v9-arayuz | 0.10.0 |
| #12 | v11-yayin | v10-olcum | 1.0.0 |
| #13 | v12-algilama | v11-yayin | 1.1.0 |
| #14 | v13-koruma | v12-algilama | 1.2.0 |
| #15 | v14-yol-haritasi | v13-koruma | 1.3.0 |
| #16 | v15-kaliplar | v14-yol-haritasi | 1.4.0 |
| #17 | v18-kural-paketi | v15-kaliplar | 1.7.0 |
| #18 | v19-aciklanabilir-rapor | v18-kural-paketi | 1.8.0 |
| #19 | v17-otomatik-tarama | v19-aciklanabilir-rapor | 1.9.0 |
| #20 | v20-koruma-iyilestirme | v17-otomatik-tarama | 1.10.0 |
| #21 | v21-kararli | v20-koruma-iyilestirme | 2.0.0 |

## Önerilen yol: tek birleştirme
Ara dallar ayrı ayrı birleştirilmez; hepsi en son dalın içinde.
1. Ekrem, birleştirilecek son sürümü seçer (önerim: #21, 2.0.0; hepsini içerir).
2. O sürümün PR'ının tabanı `main` yapılır; CI yeşil olunca "Squash and merge" yerine **"Create a merge commit"** (geçmiş korunur).
3. Aradaki PR'lar "bu sürüme dahil edildi" notuyla kapatılır.
4. Sonraki sürümlerin PR'ları main'e göre yeniden tabanlanır.

Bu adımlar Ekrem'in onayıyla yapılır; onay gelince 2–4. adımları ben uygularım (yaklaşık 15 dakika).
