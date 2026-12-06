# ROADMAP — Geliştirme Yolu Haritası

Son güncelleme: 2026-12-06 · Durum: Faz 0 tamam (M0 kapandı), Faz 1'de S0–S11 çekirdeği tamam

İşaretler: `[x]` depo içinde yapıldı · `[ ]` yapılmadı. **Hiçbir özellik gerçek cihazda doğrulanmadan tamamlandı sayılmaz.**

Araya sıkışan fikirler ve “sonra ne var” listesi: [docs/ONERILER.md](docs/ONERILER.md).

---

## Faz 0 — Kuruluş (devam ediyor)

- [x] GitHub deposu, Apache-2.0 lisans, README
- [x] `PROJECT_SPEC.md` (ürün şartnamesi)
- [x] Mimari ve veri modeli belgeleri
- [x] Kütüphane ve lisans değerlendirmesi
- [x] Faz 1 somut uygulama planı: [docs/PHASE1-PLAN.md](docs/PHASE1-PLAN.md)
- [x] ADR-0001: Ink API 1.0.0 + `minSdk 26` + araç zinciri sürümleri — [docs/ADR/0001-ink-api-ve-minsdk.md](docs/ADR/0001-ink-api-ve-minsdk.md)
- [x] ADR-0003: Samsung Notes'tan içe aktarma sınırları — [docs/ADR/0003-samsung-notes-import.md](docs/ADR/0003-samsung-notes-import.md)
- [x] Geliştirme ortamının incelenmesi (Android Studio JBR 21, Android SDK platform 36, Gradle 8.13, `adb`) — cihaz: Galaxy Tab S10 Ultra (SM-X920, Android 16 / API 36)
- [x] Android proje iskeleti, ilk başarılı derleme ve cihazda açılış (M0) — `assembleDebug` yeşil (APK 9,28 MB), SM-X920'de kuruldu ve açıldı, logcat temiz (2026-12-02)

**Çıkış kriteri:** Boş bir Compose ekranı gerçek cihazda/emülatörde açılıyor ve derleme hatasız (M0, bkz. PHASE1-PLAN §4).

> Not: M0 gerçek tablette kapatıldı — `installDebug` başarılı, uygulama açıldı ve 15 sn sonra hâlâ ayakta, çökme tamponu boş. Emülatör bu makinede konuk açılışını tamamlamadı (`offline`), bu yüzden kanıt emülatörden değil gerçek cihazdan alındı.

## Faz 1 — Temel akıllı defter

Adım adım plan, dosya sırası ve bitti kriterleri: [docs/PHASE1-PLAN.md](docs/PHASE1-PLAN.md).

- [x] S0 Ana ekran ve kütüphane (defter/klasör ızgarası, favoriler, son kullanılanlar). **Klasör yönetimi tamam (2026-12-06):** kütüphanede klasör oluşturma, iç içe klasör, defteri klasöre taşıma ve klasörden köke çıkarma, klasör içinde gezinme ve geri dönüş çalışıyor; yeni defter ve içe aktarılan belge açık klasörde oluşturuluyor. **Klasör silme ve yeniden adlandırma (2026-12-06):** klasör adı değiştirilebiliyor; klasör silinince içindeki defterler silinmeden kütüphane köküne taşınıyor, alt klasörler silinen klasörün üst klasörüne bağlanıyor. Şema v7 `folder` tablosu + 6→7 göçü; 6 birim + 1 göç + 2 cihaz testi yeşil. Başlangıç ekranı kütüphane; "son kullanılanlar" sırası defterin güncellenme zamanına göre (favoriler önce)
- [x] S1 `:core:model` — stroke nokta kodeki (sürüm 1, 14 baytlık sabit kayıt) + 14 birim testi yeşil (2026-12-02)
- [x] S2 `:core:database` — Room 2.8.5 şeması v2 (6 varlık + FTS4 arama tablosu), v1→v2 göçü, 12 enstrümantasyon testi SM-X920'de yeşil (2026-12-02)
- [x] S3 `:core:ui` + navigasyon — dört tema (açık/koyu/AMOLED/kâğıt), tipografi, `SmartnoteTopBar`/`EmptyState`/`NotebookCard`, gerçek rotalı `AppNavHost` (kütüphane ↔ ayarlar), TR/EN geçişi; 5 UI testi SM-X920'de yeşil (2026-12-02)
- [x] S4 `:document` — defter/sayfa depoları ve use case'ler; kütüphane gerçek veriye bağlı (defter oluşturma, sayfa sayısı, çöpe taşıma, geri dönüşüm kutusu ve geri yükleme); 7 birim + 8 UI testi yeşil (2026-12-02). Klasör yönetimi ve kalıcı silme arayüzü sonraki adımlarda
- [x] S5 `:ink` — kalem/parmak yakalama (Compose), avuç içi reddi, ıslak mürekkep çizimi, vektörel stroke kaydı (`StrokeRepository`), sayfa düzenleyici ve geri al; 14 birim + 2 UI testi yeşil (2026-12-02). **Silgi ve Kalem/Silgi araç seçici tamam (2026-12-04):** silgi yoluna yaklaşan çizimler çizim düzeyinde silinir, Geri al son silmeyi geri getirir, silme tanıma sonucunu aramadan düşürür; 6 birim + 1 cihaz testi yeşil. **Kement seçimi tamam (2026-12-04):** kement içine alınan veya kementi kesen çizimler seçilir, sınır kutusundan sürüklenerek taşınır, tek düğmeyle silinir; geri al çizim, silme ve taşıma işlemlerini sırayla geri alır; 7 birim + 2 depo + 1 cihaz testi yeşil. **Yakınlaştırma/kaydırma tamam (2026-12-04):** sayfa katmanı 1:1–6× arasında ölçeklenir, Kaydır aracı görünümü taşır, odak noktalı yakınlaştırma ortalanmış kalır; silgi ve kement sayfa koordinatında çalıştığı için ölçekten etkilenmez (cihaz testiyle doğrulandı). **İki parmakla yakınlaştırma tamam (2026-12-05):** sayfa iki parmakla odak noktası sabit kalacak biçimde 1:1–6× arasında yakınlaştırılıp kaydırılabiliyor; jest yarım kalan çizimi/kementi/silmeyi atar ve çizim üretmez; 4 birim + 1 cihaz testi yeşil. **Fırça çeşitleri tamam (2026-12-05):** kalem, kurşun kalem, fosforlu ve dolma kalem fırçaları ince/orta/kalın uçla birleştirilir; seçim çizime araç, renk, kalınlık, saydamlık ve basınç profili olarak yazılıyor, fosforlu yarı saydam çiziliyor; **fosforlu kalem düzeltildi (2026-12-05):** basınçtan bağımsız sabit kalınlıkta ve mürekkebin altında çiziliyor, böylece üzerine yazılan yazı okunur kalıyor; 4 birim testi kalınlık/sıralama mantığını, cihaz testi kesişimde koyu mürekkebin ve mürekkep dışında sarı bandın pikselini doğruluyor. Eğim yakalama sonraki adımlarda; S Pen basıncı/av uç içi gerçek kalemle doğrulanmadı
- [x] S6 `:recognition` — ML Kit `digital-ink-recognition:19.0.0` (`tr-TR`/`en-US`), tek kuyrukta tanıma, model indirme/silme ve Wi-Fi koşulu; düzenleyicide **Tanı** + sonucun saklanması, ayarlarda model yönetimi; 13 birim + 3 uçtan uca UI testi yeşil (2026-12-02). tr-TR modeli SM-X920'de Wi-Fi ile indirildi ve sentetik çizim gerçek ML Kit ile tanındı; dil arayüz diline bağlı
- [x] S7 `:search` — FTS4 indeksi (`search_fts`/`search_doc`), Türkçe `I/ı`–`İ/i` normalizasyonu ve tırnaklı önek sorgusu, tanınan metnin indekslenmesi, arama ekranı ve sonuçta sayfa + bölge çerçevesi; geri alma indeksi düşürüyor; 19 birim + 2 uçtan uca UI testi yeşil (2026-12-02). Yalnız mürekkep kaynağı indeksleniyor; gövdeleme/yazım toleransı yok
- [x] S8 `:pdf` — SAF ile PDF açma, `PdfRenderer` ile sayfa çizimi, sayfa puntosunda vektörel el yazısı açıklama, açıklamaları PDF içerik SHA-256'sıyla `pdf_annotation` tablosunda (şema v3) kalıcı saklama ve aynı PDF açılınca geri yükleme, tüm sayfaları açıklamalarla dışa aktarma; 10 birim + 4 cihaz testi yeşil (2026-12-02). **Aranabilir PDF/metin çıkarma tamam (2026-12-04):** kaynak PDF'in sayfa metni `PDFBox` ile çıkarılıp dışa aktarılan sayfalara görünmez metin katmanı olarak yazılıyor; 3 cihaz testiyle PDFBox geri okunarak doğrulandı (metinsiz PDF'te katman atlanıp dışa aktarma yine tamam). **Seçili sayfa dışa aktarma tamam (2026-12-04):** başlıktaki **Bu sayfa** düğmesi yalnızca görüntülenen sayfayı, açıklamasıyla ve metin katmanıyla birlikte dışa aktarır; kaynak PDF baytları artık açılışta önbelleğe alınmaz, dışa aktarma anında okunur (açılışta yalnızca fd kopyası tutulur; büyük PDF'lerde açılış süresi ve bellek kazancı **ölçülmedi**); 1 cihaz testiyle tek sayfa ve metin katmanı eşlemesi doğrulandı
- [x] S9 `:backup` — `.smartnote` paketi (manifest + SQLite anlık görüntüsü), manuel yedek/geri yükleme, doğrulama ve geri yükleme öncesi onay; 5 cihaz testi yeşil (2026-12-02). Zamanlanmış/otomatik paket yedeği ve bulut aktarımı sonraki adımlarda; çizimler zaten kalem kalkınca anında kaydedilir
- [x] S10 `:capture` — hızlı not ekranı, başlıksız notlar için Inbox, `text/plain` paylaşım filtresi, ana ekran widget'ı (RemoteViews); şema v4 `page.typed_text`; 3 birim + 1 cihaz testi yeşil (2026-12-02). PDF/görsel paylaşımı S11'de; widget Glance değil
- [x] S11 Samsung Notes içe aktarma (PDF/görsel) — kütüphane ve paylaşım menüsünden PDF/görsel, sayfa başına PNG zemin, şema v5 `page.background_ref`; 2 cihaz testi yeşil (2026-12-02). Parti geri alma ve gömülü PDF metni çıkarma yok; `.sdocx` kapsam dışı ([ADR-0003](docs/ADR/0003-samsung-notes-import.md))
- [x] Kurulabilir APK — imzalı release APK üretildi (2026-12-06): `assembleRelease` yeşil, APK 47,7 MB (`versionName 0.1.0`, `versionCode 1`, arm64-v8a), imza `apksigner verify --print-certs` ile doğrulandı (RSA 4096, SHA-256 `16:9A:AA:C0:…:7D:B2:69:32`, geçerlilik 2054-04-23). Keystore depo dışında (`~/.smartnote/release.jks`), parolalar git dışı `secrets.properties`; `signingConfigs` bunları okuyor, dosya yoksa release imzasız derleniyor. SM-X920'de debug kurulumu kaldırılıp release APK kuruldu; kütüphane açıldı, çökme tamponu boş. R8 küçültme kapalı, sürüm dağıtımı/`versionCode` artırımı yok

**Çıkış kriteri:** Şartnamenin §12 kabul kriterlerinden en az 9'u gerçek cihazda kanıtla karşılanır.

## Faz 2 — Profesyonel çalışma

- [x] Sayfa yönetimi (ekle/sil/sırala/döndür/kırp/birleştir/böl) — `PdfBox-Android` ile, ek lisans gerekmez ([ADR-0004](docs/ADR/0004-gelismis-pdf-duzenleme.md), 2026-12-06). **Kod ve arayüz tamam (2026-12-06):** değişmez `PdfPagePlan` + `PdfPageWriter` (raster plan, döndürme/kırpma tek matris, açıklamalar vektörel, metin katmanı korunur), görüntüleyicide **Sayfalar** paneli (⟲ ↻ ↑ ↓ Kırp Sil, boş sayfa, birleştir, sıfırla), kırpma/aralık diyalogları ve seçimli **Dışa aktar**; 24 birim testi yeşil. **Cihazda doğrulandı (2026-12-06, SM-X920 / Android 16):** `PdfPageManagementTest` 3+2 sayfalık kaynakta sil/taşı/döndür/kırp/boş sayfa/birleştir planını 5 sayfaya yazdı — sayfa boyutları (400×300, 150×320, 300×400, 200×300, 200×300) ve sıra doğru, döndürmede kırmızı işaret sağ üste taşındı, kırpılan sayfada mürekkep açıklaması doğru piksel bandında, boş sayfa tamamen beyaz, metin katmanı `Sayfa 3 / Sayfa 1 / (boş) / Ek 1 / Ek 2` (silinen `Sayfa 2` yok); çıktı PDF Adobe Acrobat'ta sorunsuz açıldı. Aralıkla bölme yalnız birim testleriyle kapsanıyor. 120 sayfada ölçüm (2026-12-06): 13,7 s (≈115 ms/sayfa), tepe PSS +1,6 GB, çıktı 16,5 MB ([ADR-0004](docs/ADR/0004-gelismis-pdf-duzenleme.md))
- [ ] 100+ sayfalık PDF'lerde bellek azaltımı ve dışa aktarmada ilerleme göstergesi — [ADR-0004](docs/ADR/0004-gelismis-pdf-duzenleme.md) ölçümünün (2026-12-06) açık bıraktığı iş; adım adım plan [docs/PDF-BELLEK-PLAN.md](docs/PDF-BELLEK-PLAN.md). **Ölçülen sınır:** 120 sayfalık A4 dosyada dışa aktarma 13,7 s (≈115 ms/sayfa), tepe PSS 129 MB → 1.763 MB (**+1.634 MB**); farkın neredeyse tamamı native heap (1.625 MB) ve `PdfDocument` sayfa başına ≈14 MB biriktirdiği için maliyet sayfa sayısıyla doğrusal büyüyor. 11,8 GB RAM'li SM-X920'de tamamlandı; 4 GB sınıfı cihazlarda 100+ sayfada OOM riski var. Ayrıca dışa aktarma diyalogu ilerleme yüzdesi göstermediği için uzun işte arayüz donmuş görünüyor. **Yapılacak:** render genişliğini düşürmek ve sayfaları tek tek yazıp bitmap'i bırakmak (akış) ile belleği sayfa sayısından bağımsız hale getirmek, uzun dışa aktarmaya iptal edilebilir ilerleme göstergesi eklemek ve sonucu aynı `PdfPageScaleTest` ile yeniden ölçmek (hedef: 100+ sayfada 4 GB sınıfı cihazda OOM yok, ilerleme görünür). **Parçalı yazma tamam (2026-12-06):** sayfalar 8'lik parçalar hâlinde yazılıp `PDFMergerUtility` ile birleştiriliyor, metin katmanı parça başına ekleniyor; 120 sayfada 10,1 s ve tepe PSS +148 MB (taban 13,7 s / +1.634 MB), 360 sayfada 31,8 s ve +148 MB (native tepe 135 MB, Java tepe 154 MB), çıktı +%0,4; `PdfPageManagementTest`, `PdfSearchableExportTest` ve yeni `PdfPageWriterChunkTest` cihazda yeşil. Render genişliğini düşürmeye gerek kalmadı (360/120 tepe oranı %104). **İlerleme ve iptal tamam (2026-12-06):** dışa aktarma sırasında kapatılamaz diyalogda sayfa sayacı (RENDER), aşama metni (metin katmanı/birleştirme) ve **İptal** var; iptal `PdfExportCancelled` ile boş çıktı bırakıyor. `PdfExportProgressTest` (2) ve `PdfExportViewModelTest` (2) ile birlikte `PdfPageManagementTest`, `PdfPageWriterChunkTest` ve `PdfSearchableExportTest` cihazda yeşil. ADR'ye ikinci ölçüm ve iptal sınırları Adım 5'te yazılacak; o zamana kadar madde açık
- [ ] İleri düzey PDF içerik düzenleme (mevcut metin/görseli değiştirme) — ticari SDK bütçesi ayrılmadı; **ADR-0004 ile ertelendi**. **Ücretsiz yol denendi (2026-12-06):** 8 birim + 4 cihaz testi (SM-X920). Basit tek baytlık ASCII PDF'lerde dize değişimi çalışıyor; **5 gerçek PDF'nin 4'ünde değişim 0**, yalnız ASCII metinli ve Type0 olmayan fontlu dosyada 1 değişim (satır sayısı korundu, %2,1 küçüldü, 68 ms). **Türkçe metin değişimi hiç çalışmadı** (0/3); engel gömülü font değil, Type0/Identity-H kodlaması. Görsel glif doğrulaması ve satır akışı yeniden hesabı yok. Arayüzden çağrılmaz, vaat edilmez; ölçüm/teklif ADR'ye eklenmeden lisans alınmaz
- [x] Aranabilir PDF katmanı ve açıklamaların kalıcı/geri alınabilir dışa aktarımı — dışa aktarılan PDF'e görünmez metin katmanı yazılıyor ve PDFBox ile geri okunarak doğrulanıyor (2026-12-04)
- [x] Şablon kütüphanesi (Cornell, teknik, planlama, izometrik, milimetrik) — 9 yerleşik şablon; yeni defterde seçim, düzenleyicide sayfa ekleme, mevcut sayfada değiştirme, zemin çizimi ve tablet saatinden otomatik tarih/gün/saat etiketleri tamam
- [ ] Çoklu sekme ve bölünmüş ekran çalışma modu
- [ ] Programatik özel fırçalar gerekirse Ink 1.1.x geçişi (ADR-0002)
- [ ] Akıllı şekiller (elle çizileni geometrik nesneye dönüştürme)
- [ ] Katmanlar ve kilit
- [ ] Mühendislik araçları (cetvel, açıölçer, pergel, ölçülendirme, ızgaraya yapışma)
- [ ] Sembol kütüphaneleri (elektrik, hidrolik, pnömatik) + kullanıcı sembolleri
- [ ] Kaynak bağlantıları (Smart Reference)

## Faz 3 — Akıllı bilgi yönetimi

- [ ] Notlar arası bağlantılar ve bilgi grafiği
- [ ] Ses kaydı ile el yazısı zaman senkronizasyonu (Smart Audio)
- [ ] Görev yönetimi ve Microsoft To Do / Graph API altyapısı
- [ ] Markdown / Obsidian alışverişi
- [ ] Gelişmiş yedekleme ve senkronizasyon
- [ ] Zaman çizelgesi (Smart Timeline)

## Faz 4 — Yapay zekâ destekli çalışma

- [ ] Kişisel bilgi asistanı (isteğe bağlı, kullanıcı onaylı)
- [ ] PDF analiz asistanı
- [ ] Kaynak gösteren semantik arama
- [ ] Teknik öğrenme sistemi (bilgi kartı, aralıklı tekrar)
- [ ] Akıllı sınıflandırma (Inbox)

---

## Gerçek Samsung tablette doğrulanması gerekenler

Emülatörde anlamlı biçimde test edilemeyen, cihaz gerektiren maddeler. Bunlar **doğrulanmadı** durumundadır:

- Kalem basıncı ve eğiminin gerçek S Pen ile ölçülmesi
- Hover / kalem ucu önizlemesi
- Palm rejection davranışı
- S Pen fiziksel tuşu ile geçici silgi
- S Pen uzaktan hareket (air actions) desteği
- DeX modunda klavye/fare kısayolları
- AMOLED tema ve düşük gecikme ölçümleri

## Riskler

| Risk | Etki | Azaltma |
| --- | --- | --- |
| Ink API 1.1 alfa sürümünde API değişikliği | Orta | Kararlı `1.0.0` ile başlanır (ADR-0001); özel fırça gerekirse ADR-0002 ile 1.1.x'e geçilir |
| ML Kit model boyutu (~20 MB/dil) | Düşük | Modeller yalnızca kullanıcı seçince indirilsin; Wi-Fi koşulu |
| PDF motorunun lisans/maliyet sınırı | Yüksek | Faz 1'de açık kaynak (Apache-2.0) yol; ileri düzenleme için SDK kararı ayrı |
| Büyük PDF ve uzun defterlerde bellek | Yüksek | Sayfa bazlı bellek yönetimi, görünür alan dışını boşaltma, ölçüm zorunlu |
| FTS5 gereksinimi (Room varsayılanı FTS4) | Orta | Önce FTS4 ile başla; gerekirse paketli SQLite değerlendir |
| El yazısı tanıma hatası (Türkçe karakterler) | Orta | Kullanıcı düzeltmesi + kişisel sözlük akışı |
| İlk derleme takılması (SDK/JDK uyumsuzluğu) | Orta | PHASE1-PLAN §1 ortam doğrulaması, M0 kapısı |
