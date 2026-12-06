# ADR-0004 — Gelişmiş PDF düzenleme için SDK seçimi

- Durum: **Kabul edildi** (2026-12-06)
- Tarih: 2026-12-06
- Karar veren: ürün sahibi + mimari (birlikte)
- İlgili: [../../PROJECT_SPEC.md](../../PROJECT_SPEC.md) §6.3–§6.4, [../LIBRARIES.md](../LIBRARIES.md) §4, [../../ROADMAP.md](../../ROADMAP.md) Faz 2, [0003-samsung-notes-import.md](0003-samsung-notes-import.md)
- Numara notu: `ADR-0002` Ink 1.1 geçişi için ayrılmıştır.

## Bağlam

Ürün şartnamesi PDF çalışma merkezini iki ayrı yetenek olarak tanımlıyor ve bunları karıştırmıyor:

| Şartname | Yetenek | Bugünkü durum |
| --- | --- | --- |
| §6.2 | Üzerine açıklama: el yazısı, vurgu, metin kutusu, imza, form doldurma | Açıklama katmanı var (`PdfAnnotationStroke`, `pdf_annotation` tablosu); form doldurma yok |
| §6.3 | Sayfa yönetimi: ekle/sil/sırala/döndür/kırp/birleştir/böl | **Yok** |
| §6.4 | **İleri düzey düzenleme:** mevcut PDF metnini ve görsellerini doğrudan değiştirme | **Yok**; şartname bunun için SDK değerlendirmesi ve lisans raporu istiyor |

Bugünkü PDF motoru: platform `android.graphics.pdf.PdfRenderer` (render) + `PdfBox-Android` (metin çıkarma, görünmez metin katmanı). İkisi de Apache-2.0/platform lisanslı, kapalı dağıtıma uygun ve çevrimdışı.

ADR'nin çıkış sorusu: **§6.4'ü gerçekten karşılayan bir Android SDK var mı, hangi lisans/maliyetle, ve buna bugün para harcamalı mıyız?**

## Karar gerektiren kapsam ayrımı

Bu ADR'nin en önemli bulgusu: "gelişmiş PDF düzenleme" tek bir satın alma kararı değil, iki ayrı iş:

1. **Sayfa yönetimi (§6.3) ücretsiz yapılabilir.** `PdfBox-Android` sayfa ekleme/silme/sıralama/döndürme/kırpma/birleştirme/bölme ve yeni içerik ekleme API'lerini sunar; mevcut bağımlılıkla karşılanır. Bu iş için ticari SDK gerekmez.
2. **İçerik düzenleme (§6.4) ücretsiz yapılamaz.** PDFBox mevcut metni güvenilir biçimde değiştirmez: yaygın çözüm metnin üzerini beyaz dikdörtgenle kapatıp yeni metin yazmaktır; font, satır akışı, dil kodlaması ve yeniden akıtma kaybolur. Topluluk ve PDFBox belgeleri "metin değiştirme" API'si olmadığını doğruluyor ([PDFBox ana sayfa](https://pdfbox.apache.org/): oluşturma, mevcut belgeyi sayfa düzeyinde işleme, içerik çıkarma; metin değiştirme API'si yok). Şartname "desteklenmeyen özellik çalışıyormuş gibi sunulmaz" diyor; bu yüzden §6.4 için ya ticari SDK alınır ya da madde dürüstçe ertelenir.

Bu ADR **§6.4 için SDK seçimini** konu alır; §6.3 ayrı ve bağımsız ilerler.

## Adaylar

Fiyatlar 2026-12-06'da kamuya açık kaynaklardan okundu; **hiçbiri bağlayıcı teklif değildir**. Listelenen tutarlar "giriş seviyesi" reklamıdır, gerçek teklif satış görüşmesinde çıkar.

| # | Aday | Android'de içerik düzenleme | Lisans / fiyat (kamuya açık) | Kapalı dağıtıma uygun | Not |
| --- | --- | --- | --- | --- | --- |
| A | **Apryse** (eski PDFTron) | Var: sayfa içeriği düzenleme, `ContentReplacer` ile metin/görsel değiştirme, 35+ açıklama türü ([Android düzenleme örnekleri](https://docs.apryse.com/android/editing-page-content/samples)) | Modüler, teklif; giriş paketleri **$1.500'den başlıyor** ([fiyat sayfası](https://apryse.com/pricing)). Üretim için ticari lisans anahtarı zorunlu; **deneme sürümü anahtarsız ve süresiz** ([kurulum](https://docs.apryse.com/android/get-started/integration)) | Evet | Deneme anahtarsız olduğu için **cihazda ölçüm yapmak için tek engelsiz aday**. Doküman: min API 21, derleme API 35 |
| B | **Nutrient** (eski PSPDFKit) | Var: Content Editor Android'de 8.7'den beri, paragraf bazlı düzenleme 2024.1'den beri ([rehber](https://www.nutrient.io/guides/android/editor/edit-text)) | Bileşen bazlı abonelik, **app ID başına yıllık**, teklif ([lisans SSS](https://www.nutrient.io/guides/android/faq/licensing/)). İçerik düzenleme ayrıca satış ekibiyle lisansa eklenmeli | Evet | Olgun UI; bileşen modeli (Viewer + Annotations + Content Editor) maliyeti büyütür |
| C | **Foxit PDF SDK** | Var: çekirdek lisans "tam içerik düzenleme: metin, görsel, sayfa" diyor ([ürün sayfası](https://www.foxit.com/sdk/pdf)) | Yayımlanmış fiyat yok; platform ve dağıtım modeli başına teklif; **30 gün deneme, üretilen sayfalarda filigran** ([deneme/lisans](https://developers.foxit.com/documents/development-guide/pdf-sdk-android/initialize-library.html)) | Evet | Kırmızıya boyama (redaction) ayrı modül; deneme filigranı ölçümü zorlaştırır |
| D | **MuPDF** (Artifex) | Düşük seviyeli düzenleme var (içerik nesneleri, redaction, açıklama) | **AGPL-3.0 veya ticari**. AGPL tüm uygulama kaynağının açılmasını ve tescilli bileşen yasağını getirir; doküman Play Services, ML Kit benzeri bileşenleri açıkça yasaklıyor ([Android kullanımı](https://mupdf.readthedocs.io/en/latest/guide/using-with-android.html)). Ticari: teklif; App Kit'ler 2021'de **$749/uygulama/platform** duyurulmuştu ([PDF Association](https://pdfa.org/new-mupdf-app-kits-deliver-fast-easy-and-affordable-pdf-functionality-to-android-and-ios-developers)) | Ticari lisansla | AGPL yolu ML Kit (tescilli) kullandığımız için **kapalı**; ticari fiyat güncel değil, doğrulanmalı |
| E | **Adobe PDF Library** | Var (Acrobat çekirdeği) | OEM/ISV lisansı, teklif; uç kullanıcı lisansları ~$5.999'dan başlıyor ([karşılaştırma](https://www.datalogics.com/adobe-pdf-library-vs-apryse-vs-nutrient)) | — | **Android yok**: resmî platform listesi Windows, macOS, Linux ([Adobe PDFL](https://developer.adobe.com/acrobat-pdfl-sdk/pdfl/)). Cihaz üstü Android için elenir |
| F | **Kendi düzenleyicimiz** (`PdfBox-Android` + içerik akışı işleme) | Kısmi: dize değişimi çalışıyor (denendi, aşağıya bakın) | Apache-2.0, **0 ₺** | Evet | Dize değiştirme gerçek; satır akışı, font alt kümesi ve düzen yeniden kurulmuyor. "Metin düzenleme" olarak vaat edilemez. Bakım yükü yüksek |
| G | **iText 7** | Kısmi | AGPL-3.0 veya ticari ([LIBRARIES.md](../LIBRARIES.md) §4) | Ticari lisansla | AGPL yolu D ile aynı nedenle kapalı |

**Elenenler:** E (Android desteği yok), D ve G'nin AGPL yolu (ML Kit/tescilli bileşen), F (şartnameyi karşılamıyor).

## Değerlendirme kriterleri

Karar bu sırayla verilir; hiçbiri tek başına yeterli değil:

1. **Gerçekten metin değiştirebiliyor mu?** Font, punto, renk ve satır akışını koruyarak; **Türkçe karakterlerle** (ı/İ/ş/ğ/ç/ö/ü). Değiştirme sonrası belge başka okuyucuda bozulmuyor mu?
2. **Mevcut mimariyle uyum.** Mürekkep açıklama katmanımız ayrı tutuluyor (`pdf_annotation`); SDK yalnız `:pdf` modülü içinde, arkasında kendi arayüzümüzle yaşamalı. Render'ı da devralacak mı, yoksa yalnız düzenleme mi?
3. **Lisans ve maliyet.** Yıllık/abonelik mi, süresiz mi; app ID başına mı; kişisel kullanımdan Play Store dağıtımına geçince maliyet nasıl değişiyor? Gizli lisans anahtarı APK'da taşınacak (kaçınılmaz) — `secrets.properties` deseniyle repoya girmez.
4. **Çevrimdışı ve gizlilik.** Tüm işlem cihazda mı? Notlar hiçbir sunucuya gitmiyor mu (mimari §7)?
5. **APK boyutu ve açılış süresi.** Bugünkü release APK 47,7 MB; ticari SDK eklentisi ölçülür (tahmin yazılmaz).
6. **Geri alınabilirlik ve orijinalin korunması.** Şartname: orijinal PDF korunur, düzenlemeler geri alınabilir saklanır. SDK kendi geri al yığınını mı veriyor, biz mi kuruyoruz?
7. **Bakım ve çıkış yolu.** SDK sürüm desteği, Android sürüm uyumu (targetSdk 36), satıcı değişiminde `:pdf` modülü içindeki sarmalayıcının değiştirilebilirliği.

## Karar (2026-12-06)

1. **Ticari PDF SDK satın alınmaz.** Şu an bütçe ayrılmıyor; Apryse, Nutrient ve Foxit lisansı alınmaz. §6.4 (mevcut metni/görseli doğrudan değiştirme) **ertelenir** ve tamamlanmış sayılmaz.
2. **§6.3 sayfa yönetimi `PdfBox-Android` ile yapılır.** Mevcut bağımlılık, ek lisans yok. Kapsam: sayfa ekleme, silme, yeniden sıralama, döndürme, kırpma, birleştirme, bölme, araya boş sayfa ekleme. Bu iş ROADMAP'te ayrı madde olarak açılır.
3. **§6.4 kapalıyken hiçbir arayüz "metni düzenle" vaat etmez.** PDF ekranına yalnız açıklama (§6.2) ve sayfa işlemleri (§6.3) girer; şartnamenin "desteklenmeyen özellik çalışıyormuş gibi sunulmaz" kuralı geçerlidir.
4. **Gelecekteki karar için ölçüm planı hazır tutulur.** İhtiyaç doğarsa Apryse (anahtarsız deneme) ve Nutrient (deneme lisansı) **karşılaştırmalı** olarak SM-X920'de gerçek dosyalarla ölçülür; ölçüm sonuçları ve alınan teklifler bu ADR'ye eklenmeden lisans alınmaz. Deneme ücretsizdir, satın alma taahhüdü doğurmaz.
5. **Dağıtım modeli kişisel/kapalı kullanım** olarak varsayılır. Play Store dağıtımına geçilirse lisans modeli (Nutrient'ın app ID başına yıllık aboneliği gibi) yeniden değerlendirilir.
6. **Ücretsiz yol denendi ve kayda geçti (2026-12-06).** Beş gerçek PDF ve iki sentetik dosyayla ölçüldü: 5 gerçek dosyanın 4'ünde hiç değişim olmadı, değişen tek dosya ASCII metinliydi; **Türkçe metin değişimi hiç çalışmadı**. Engel gömülü font değil, Type0/Identity-H (CID) kodlaması. Bu yüzden §6.4 hâlâ ertelenmiş sayılır ve deneme kodu arayüzden çağrılmaz.

**Reddedilen varsayım:** "Açık kaynak PDFBox ile metin düzenlemesi yaparız." Bu, font/akış yeniden kurulumu gerektirir; şartnamenin §6.4 kabulünü karşılamaz ve kullanıcıya bozuk belge üretme riski taşır.

## Karar girdileri (2026-12-06)

| # | Soru | Yanıt |
| --- | --- | --- |
| 1 | Yıllık ticari SDK bütçesi var mı? | **Yok — yalnız ücretsiz yol** |
| 2 | Kapsam? | **Yalnız sayfa yönetimi (§6.3)**; içerik düzenleme (§6.4) ertelendi |
| 3 | Pilot? | İleride **Apryse + Nutrient karşılaştırmalı** deneme ölçümü; bugün ödeme yok |
| 4 | Dağıtım? | **Kişisel/kapalı kullanım** |
| 5 | Cihaz üstü zorunlu mu? | Evet; bulut düzenleme kapsam dışı (mimari §7) |

## Sonuçlar

**Olumlu**

- Bütçesiz ilerleme: §6.3 PDFBox ile hemen başlar, dış bağımlılık eklemez.
- Kapalı dağıtım ve çevrimdışı kural bozulmuyor; APK'da üçüncü taraf lisans anahtarı taşınmıyor.
- §6.4'ün bedeli ve seçenekleri yazılı; karar veriye (ölçüm + teklif) bağlandı, unutulmuyor.

**Olumsuz / kabul edilen maliyet**

- Mevcut PDF metnini/görselini değiştirme yeteneği **yok**; kullanıcı bunu bir PDF okuyucudan bekleyebilir. Arayüz bunu vaat etmeyecek.
- İleride lisans alınırsa ölçüm, entegrasyon ve APK boyutu işi baştan yapılacak (bugün yapılmıyor).
- Sayfa yönetimi PDFBox ile bellek/CPU açısından ölçülmeli; büyük PDF'lerde süre ölçülmeden "hızlı" denmez.

## Ücretsiz yol denemesi (2026-12-06)

"Ticari SDK olmadan metin değiştirilemez" varsayımı ölçüldü. `:pdf` modülüne deneme kodu eklendi (arayüzden çağrılmaz): `PdfContentTextRewriter` içerik akışındaki `Tj`/`TJ`/`'`/`"` operatörlerinin dize işlenenlerini yeniden yazar, `PdfTextReplacer` bunu PDFBox ile sayfa içerik akışına uygular.

| Deneme | Sonuç |
| --- | --- |
| `Tj` içindeki dize değişimi (birim, 8 test) | **Çalışıyor** — eşleşme, kaçışlama, onaltılı dize, çoklu geçiş |
| `TJ` dizisinde tek dize (birim) | **Çalışıyor** |
| `TJ` dizisinde parçalanmış metin (`[(Do) (nya)]`) | **Çalışmıyor** — bilinen sınır, testle sabit |
| `Tj` dışındaki dizeler (sözlük/ActualText) | **Değişmiyor** — istenen davranış, testle sabit |
| Uçtan uca: PDFBox ile PDF üret → değiştir → `PDFTextStripper` ile geri oku (SM-X920, 2 test) | **Çalışıyor** — 1 değişiklik sayıldı, eski metin kalmadı, eşleşmeyen durumda belge değişmedi |

### Gerçek dosya ölçümleri (SM-X920, 2026-12-06)

Tabletten alınan beş gerçek PDF (Türkçe dosya adları dahil) ve iki sentetik dosya `PdfTextReplacerTest`
ile ölçüldü. Her dosyada çıkarılan metinden Türkçeye özgü karakter içeren ilk sözcük seçilip
`SMARTNOTE` ile değiştirilmeye çalışıldı; süre, çıktı boyutu, satır/karakter sayısı ve yeni metnin
geri okunması kaydedildi.

| Dosya | Boyut | Çıkarılan metin | Fontlar | Değişim | Çıktı | Süre |
| --- | --- | --- | --- | --- | --- | --- |
| 2026-07-01 Questions to OEM (Sibros) | 164.137 B | 3.613 karakter, 96 satır | 4× Type0 gömülü (Nunito, ArialMT) | **0** | 164.137 B (aynı) | 226 ms |
| ALGOTEAM_12Hol_Haftalik_Takip | 77.448 B | 6.198 karakter, 346 satır | Helvetica (gömülü değil) + DejaVuSans TrueType gömülü | **0** | 77.448 B (aynı) | 71 ms |
| ALGOTEAM_Genel_Toplanti_Notu | 45.693 B | 240 karakter, 13 satır | Helvetica + DejaVuSans TrueType gömülü | **0** | 45.693 B (aynı) | 5 ms |
| BOK-000-5004-G datasheet | 962.977 B | 5.197 karakter, 197 satır | 6 TrueType + 1 Type0, hepsi gömülü | **0** | 962.977 B (aynı) | 60 ms |
| Bulletin_ZZ1103 (Frutiger) | 188.421 B | 5.345 karakter, 165 satır | 3× TrueType gömülü alt küme | **1** | 184.435 B (−3.986 B, −%2,1) | 68 ms |
| Sentetik: Helvetica + ASCII | 840 B | 1 satır | Type1, gömülü değil | **1** | 816 B (−24 B) | 3 ms |
| Sentetik: Roboto + Türkçe | 4.617 B | 30 karakter, 1 satır | Type0 alt küme, gömülü | **0** | 4.617 B (aynı) | 6 ms |

**Ölçülen sonuçlar**

- **Türkçe metin değişimi 0/3:** Türkçe sözcükler (`MAKİNE`, `TARİH`, sentetik `notu`) hiçbir dosyada değişmedi. Nedeni iki katmanlı: Türkçe karakterler WinAnsi tek bayt kodlamasında yok ve modern üreticiler metni Type0/Identity-H (glyph kimliği) olarak yazıyor; içerik akışındaki baytlar Unicode değil.
- **Gömülü font tek başına engel değil:** Frutiger dosyasında font gömülüydü (3 alt küme) ve ASCII sözcük değişti. Engel, fontun gömülü olması değil **CID/Type0 kodlaması**.
- **Düzen korunuyor (başarılı durumda):** satır sayısı 165 → 165, karakter 5.345 → 5.347 (7 harflik sözcük 9 harfe çıktı). Satır akışı yeniden hesaplanmadığı için daha uzun değiştirmelerde taşma riski sürüyor.
- **Glif:** yeni metin `PDFTextStripper` ile doğru okundu (`SMARTNOTE`), yani kod→Unicode eşlemesi tutarlı. **Görsel render karşılaştırması yapılmadı**; gliflerin ekranda doğru göründüğü doğrulanmış sayılmaz. `PDFont.encode("SMARTNOTE")` bu dosyada başarısız oldu (alt küme kodlaması), bu yüzden render doğrulaması olmadan "glifler doğru" denemez.
- **Kaydetme:** başarılı değişimde dosya %2,1 küçüldü (yeniden serileştirme) ve 68 ms sürdü; başarısız durumlarda **belge baytları hiç değişmedi** (orijinal baytlar döndü), yani bozuk dosya üretilmedi.
- **Kapsam dışı kalanlar:** görsel render karşılaştırması, satır akışı/yerleşim yeniden hesabı, metin sığmama/taşma, satır içi görüntülü sayfalar (atlanır), şifreli PDF'ler.

**Sonuç:** Ücretsiz yol *dize değiştirme* olarak gerçek ve güvenli (başarısızsa dosyaya dokunmuyor), ama **gerçek dosyalarda pratikte kullanılamaz**: 5 gerçek dosyanın 4'ünde hiç değişiklik olmadı, değişen tek dosya ASCII metinli ve Type0 olmayan fontluydu; Türkçe metin değişimi hiç çalışmadı. §6.4 karşılanmış sayılmaz; deneme kodu korunur, arayüzden çağrılmaz.

## Uygulama notu — sayfa yönetimi (2026-12-06)

§6.3 kapsamı (ekle / sil / yeniden sırala / döndür / kırp / birleştir / aralık böl) **raster plan** üzerinden uygulandı; ticari SDK kullanılmadı.

- **Plan modeli:** `PdfPagePlan` (değişmez) bir çıktı listesi tutar: her giriş ya kaynak PDF'in bir sayfası (`PdfPlanPage.Source(document, pageIndex)`) ya da uygulamanın ürettiği boş sayfa (`PdfPlanPage.Blank(widthPoints, heightPoints)`); her girişte ayrıca döndürme (0/90/180/270) ve kırpma (`PdfCrop`) vardır. Ekleme, silme, sıralama, döndürme, kırpma, belge ekleme ve aralık seçimi plan kopyası döndürür.
- **Yazma:** `PdfPageWriter` planı sırayla `PdfRenderer` ile rasterize eder (varsayılan 1600 px genişlik), döndürme/kırpmayı tek bir `Matrix` ile uygular, açıklamaları aynı dönüşümle **vektörel** olarak çizer, ardından sayfa metnini `PdfTextLayer` ile görünmez metin katmanı olarak geri ekler. Boş sayfa beyaz zemin olarak yazılır.
- **Kırpma koordinatı:** oranlar kaynak sayfanın **döndürme öncesi** koordinatındadır; yazıcı döndürmeyi kırpma dikdörtgenine `Matrix.mapRect` ile uygular, böylece 90/270 döndürmede de doğru bölge kalır.
- **Orijinal korunur:** çıktı her zaman ayrı dosyaya yazılır; kaynak PDF'e yazılmaz. Dışa aktarma seçenekleri: tüm plan, tek sayfa, aralık (`1-3,5`).
- **Arayüz:** görüntüleyicide **Sayfalar** paneli (satır bazında ⟲ ↻ ↑ ↓ Kırp Sil, boş sayfa ekleme, birleştirme, planı sıfırlama), kırpma diyalogu (önizleme + dört oran kaydırıcısı), aralık diyalogu ve **Dışa aktar** menüsü.

**Sınırlar (ölçülmedi / yapılmadı):** içerik akışı yeniden yazılmadığı için çıktı sayfaları görüntüdür — metin seçilebilir kalır (görünmez katman) ama vektörel metin kalitesinde değildir; dosya boyutu büyür. Açıklamalar sayfa kimliği yerine kaynak sayfa + konumla taşındığı için yeniden sıralama/silme sonrası hangi açıklamanın hangi sayfaya düştüğü cihaz testinde piksel bandıyla doğrulandı. 100+ sayfalık dosyada süre/bellek 2026-12-06'da ölçüldü (aşağıdaki adım 4 ve ölçüm bölümü). `PdfPagePlan` için 24 birim testi yeşil; `:app:compileDebugKotlin` ve `:app:compileDebugAndroidTestKotlin` geçiyor.

**Cihaz doğrulaması (2026-12-06, SM-X920 / Android 16, `PdfPageManagementTest`):** 3 sayfalık kaynak + 2 sayfalık ek belge üzerinde `sil(1) → taşı(0,1) → döndür(0) → kırp(1) → araya boş sayfa → belge ekle` planı 5 sayfaya yazıldı. Sayfa boyutları ve sırası beklenenle eşleşti (`400×300, 150×320, 300×400, 200×300, 200×300`); döndürülen sayfada kaynak sol-üstteki kırmızı işaret sağ üste taşındı (sol üst/alt beyaz); kırpılan sayfada mürekkep açıklaması doğru piksel bandında çıktı, yanlış bantta koyu piksel yok; boş sayfa tamamen beyaz; metin katmanı sırasıyla `Sayfa 3 / Sayfa 1 / (boş) / Ek 1 / Ek 2` ve silinen `Sayfa 2` çıktıda yok. Çıktı PDF'i `adb` ile dışa alınıp cihazda **Adobe Acrobat**'ta açıldı; döndürülmüş sayfa, kırmızı işaret ve metin doğru göründü.

## Ölçüm — 100+ sayfada süre ve bellek (2026-12-06)

Doğrulama adımı 4, SM-X920'de (Android 16, 11,8 GB RAM, uygulamanın bellek sınıfı 256 MB) `PdfPageScaleTest` ile ölçüldü. Sentetik 120 sayfalık A4 kaynak (65 KB; her sayfada başlık şeridi, sayfa numarası ve 14 satır metin) üretim varsayılanlarıyla (`renderWidthPx = 1600`, aranabilir metin katmanı açık, açıklama yok) dışa aktarıldı. Plan kimlik + 10 sayfada döndürme + 1 sayfada kırpma içeriyor, böylece sayfa sayısı 120 kalıyor; dönüşümlerin ek maliyeti ayrı ölçülmedi. Süre `SystemClock.elapsedRealtime`, bellek 20 ms aralıkla `Debug.getMemoryInfo` ve `Debug.getNativeHeapAllocatedSize` örneklenerek alındı. **Tek koşu**; eşik iddiası yoktur, süre cihaz ve önbellek durumuna göre değişir.

| Ölçüm | Değer |
| --- | --- |
| Sayfa sayısı | 120 (A4) |
| Kaynak boyutu | 65 KB |
| Kaynak PDF üretimi (test yardımcısı) | 355 ms |
| Açılış — sayfa boyutları dahil | 984 ms |
| Dışa aktarma — raster + metin katmanı | 13.751 ms |
| Sayfa başına | ≈115 ms |
| Çıktı boyutu | 16.120 KB (16,5 MB), kaynağın ≈250 katı |
| PSS | taban 129 MB → tepe 1.763 MB (**fark 1.634 MB**) |
| Java yığını | taban 5 MB → tepe 109 MB (sınır 256 MB) |
| Native heap | taban 7 MB → tepe 1.625 MB |
| Doğruluk | Çıktı 120 sayfa; ilk/son sayfanın metin katmanı (`Sayfa 001`, `Sayfa 120`) okundu |

**Ölçülen sonuçlar**

- **Süre doğrusala yakın:** 120 sayfa ≈13,7 s, sayfa başına ≈115 ms. 100+ sayfalık dışa aktarmada ilerleme göstergesi olmadan arayüz donmuş görünür; bugünkü dışa aktarma diyalogu ilerleme yüzdesi göstermiyor.
- **Asıl kısıt bellek, süre değil:** PSS farkının neredeyse tamamı native heap (1.625 MB). `PdfDocument` sayfaları sıkıştırmadan biriktirdiği için maliyet sayfa başına ≈14 MB (1600 px genişlikte A4 bitmap) ve sayfa sayısıyla doğrusal büyüyor. 11,8 GB RAM'li tablette tamamlandı; 4 GB sınıfı cihazlarda 100+ sayfa OOM riski taşır. Bu ölçümde OOM görülmedi.
- **Java yığını sınırda değil:** tepe 109 MB / 256 MB; yani darboğaz uygulama heap'i değil, `PdfDocument`'ın native tarafı.
- **Çıktı büyümesi belirgin:** 65 KB kaynak → 16,5 MB çıktı (≈250 kat), çünkü sayfalar görüntü olarak yazılıyor; görünmez metin katmanı bu boyutun küçük bir kısmı.
- **Açılış makul:** 120 sayfanın boyutlarını okumak 984 ms; dışa aktarma süresinin yanında küçük.
- **Kapsam sınırı:** kaynak metin ağırlıklı sentetik bir dosya; taranmış ya da görsel ağırlıklı PDF'lerde raster çıktı ve bellek daha büyük olur. Soğuk/ıcak önbellek ayrımı ve ikinci koşu yapılmadı; ölçüm `PdfPageScaleTest` ile yinelenebilir.

**Sonuç:** Sayfa yönetimi 120 sayfada doğru çalışıyor ve kabul edilebilir sürede bitiyor, ancak bellek kullanımı sayfa sayısıyla doğrusal ve yüksek. Bellek azaltımı (daha düşük render genişliği, sayfa sayfa akış) ve ilerleme göstergesi bu ADR'nin kapsamı dışında bırakıldı; 100+ sayfada güvenilir kullanım için ayrı bir iyileştirme maddesi gerekir.

## Doğrulama adımları (§6.3 sayfa yönetimi)

1. Bir PDF'te sayfa sil, yeniden sırala, döndür, kırp; kaydet ve başka okuyucuda aç. — *Yapıldı (2026-12-06): cihaz testi + Adobe Acrobat.*
2. İki PDF'i birleştir, bir PDF'i aralıklarla böl; sayfa sayıları ve sıra eşleşsin. — *Birleştirme cihaz testinde; aralıkla bölme yalnız birim testlerinde.*
3. İşlem sırasında açıklama katmanı (`pdf_annotation`) ve metin katmanı bozulmasın; sayfa kimliği değişen açıklamalar raporlanır. — *Mürekkep ve metin katmanı cihaz testinde doğrulandı.*
4. 100+ sayfalık dosyada süre ve bellek ölçülür, sonuç bu ADR'ye yazılır. — *Yapıldı (2026-12-06): `PdfPageScaleTest`, 120 sayfa, 13.751 ms (≈115 ms/sayfa), tepe PSS +1.634 MB; ayrıntılar yukarıdaki ölçüm bölümünde.*
5. Orijinal dosya değişmeden kalır (SHA-256); çıktı ayrı dosyaya yazılır.

## Doğrulama adımları (§6.4, yalnızca ileride açılırsa)

Gerçek dosyalarla, SM-X920'de, ölçüm sonuçları bu ADR'ye tablo olarak yazılır:

1. **Dosya kümesi:** (a) Türkçe metinli 10 sayfalık rapor, (b) taranmış PDF (metin katmanı yok), (c) teknik çizim PDF'i, (d) 100+ sayfalık büyük dosya.
2. **Metin değiştirme:** bir paragrafta kelime değiştir; font/punto/renk korunuyor mu, satır akışı bozuluyor mu, Türkçe karakterler doğru mu, dosya başka okuyucuda açılıyor mu?
3. **Görsel değiştirme:** bir görseli değiştir; konum/boyut korunuyor mu?
4. **Mürekkep katmanı:** düzenlenmiş sayfaya kalemle yaz; uygulama yeniden açıldığında açıklama hâlâ doğru konumda mı (sayfa koordinatı kayması yok mu)?
5. **Geri al:** düzenleme geri alınabiliyor mu; orijinal baytlar korunuyor mu (SHA-256 karşılaştırması)?
6. **Boyut/süre:** APK boyutu farkı, soğuk açılış, ilk sayfa render süresi, kaydetme süresi — önce/sonra.
7. **Lisans:** APK'da anahtar var mı, anahtar repoya girmiyor mu (`secrets.properties`), lisans reddi davranışı (anahtarsız uygulama ne yapıyor)?

Pilot tamamlanmadan hiçbir belge "gelişmiş PDF düzenleme çalışıyor" demez; ROADMAP maddesi `[x]` yapılmaz.

## Yeniden değerlendirme tetikleri

- Apryse/Nutrient/Foxit Android'de içerik düzenlemeyi ücretsiz katmana taşırsa.
- PDFBox veya PDFium tarafında güvenilir metin değiştirme API'si çıkarsa (F yeniden yarışır).
- MuPDF ticari fiyatı, Apryse giriş paketinin belirgin altına inerse (D yeniden değerlendirilir).
- Proje AGPL'e geçecek şekilde yeniden lisanslanırsa ve ML Kit'ten çıkılırsa (D/G'nin ücretsiz yolu açılır).
- İçerik düzenleme ürün için zorunlu hale gelirse (kullanıcı geri bildirimi veya rakip baskısı) §6.4 yeniden açılır ve bütçe sorusu yeniden sorulur.
