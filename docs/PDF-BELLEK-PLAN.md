# PDF — 100+ sayfada bellek azaltımı ve ilerleme göstergesi: uygulama planı

Durum: Adım 0–4 tamam, sırada Adım 5 (ADR ikinci ölçüm ve kapatma) (2026-12-06) · Bağlı karar: [ADR-0004](ADR/0004-gelismis-pdf-duzenleme.md) · Yol haritası: [ROADMAP](../ROADMAP.md) Faz 2

Bu belge, ADR-0004'ün 120 sayfalık ölçümünden sonra açık bırakılan iki işi sıraya koyar:
dışa aktarmanın belleğini sayfa sayısından bağımsız hale getirmek ve uzun dışa aktarmada
ilerleme/iptal göstermek. Her adımın işi, doğrulaması ve bitiş koşulu aşağıdadır.

## Bugünkü darboğaz (kod okuması)

- `PdfPageWriter` bütün sayfaları **tek** `android.graphics.pdf.PdfDocument` içine çizer ve
  `writeTo()` yalnızca sonda çağrılır; 120 A4 sayfası 1600 px'te aynı anda native bellekte durur.
- Ardından raster PDF tamamen `ByteArrayOutputStream`'a, `PdfTextLayer.addTextLayer` içinde bir kez
  daha `PDDocument`'a ve tekrar byte dizisine alınır; `searchableTexts` ayrıca kaynak belgenin
  tamamını (≤ 32 MB) okur.
- `PdfUiState.exporting` yalnızca bir bayrak; ilerleme, aşama veya iptal yok. `PdfScreen` üst
  çubukta "Dışa aktarılıyor" yazıyor.

## Taban ve kabul ölçütleri

ADR-0004'teki ilk ölçüm (SM-X920 / Android 16, 11,8 GB RAM, memoryClass 256 MB; 120 sayfa,
1600 px, metin katmanı açık, tek koşu): 13.751 ms (≈115 ms/sayfa), tepe PSS 129 → 1.763 MB
(**+1.634 MB**), native heap tepe 1.625 MB, Java tepe 109 MB / sınır 256 MB, çıktı 16.120 KB.

Adım 0'da parametreli test ile alınan 3 koşuluk taban aşağıdaki "Adım 0 sonucu" bölümüne yazılır.

İç kabul ölçütleri (ürün vaadi değil, bu işin bitiş eşiği):

| Ölçüt | Hedef |
| --- | --- |
| 120 sayfada tepe PSS farkı | ≤ 350 MB (taban 1.634 MB) |
| Belleğin sayfa sayısına duyarlılığı | 360 sayfada tepe PSS, 120 sayfanın tepe değerinin ≤ %120'si |
| Süre | sayfa başına ≤ 150 ms (taban ≈115 ms; parça birleştirme payı dahil) |
| Doğruluk | sayfa sayısı, boyutlar, döndürme/kırpma pikseli, açıklama bandı ve metin katmanı bugünküyle aynı |
| Çıktı boyutu | tabana göre ±%10 |
| İlerleme | 0'dan toplama tekdüze artan, son değer = toplam; iptal en geç bir sayfa sınırında (≤ 1 sn) etkili |

Sınır: 4 GB sınıfı cihaz yok. "Bellek sayfa sayısından bağımsız" özelliği 360 sayfalık koşu ve PSS
tavanıyla **vekil** olarak kanıtlanır; gerçek 4 GB cihaz denemesi yapılmadı diye yazılır.

## Adım 0 — PDFBox API doğrulaması ve parametreli ölçüm altyapısı

**İş**

1. `PDFBox-Android 2.0.27.0` içinde planın dayandığı API'lerin varlığını doğrula; sürüm
   yükseltmelerinde sessizce kaybolmasın diye bir birim testiyle sabitle
   (`pdf/src/test/.../PdfBoxCapabilitiesTest.kt`).
2. `PdfPageScaleTest`'i parametreli yap: sayfa sayısı, render genişliği ve koşu sayısı
   instrumentation argümanıyla verilir (`-e pageCount 120 -e renderWidthPx 1600 -e runs 3`),
   sonuç `cacheDir/olcum-<sayfa>-sayfa.txt` dosyasına ve `PdfScale` logcat etiketine yazılır.
   Rapor her koşuyu ve medyanı içerir.
3. Aynı testle 120 sayfada 3 koşuluk taban ölçümü al.

**Doğrulama**

- `:pdf:testDebugUnitTest` → `PdfBoxCapabilitiesTest` yeşil.
- `:app:assembleDebug` + `:app:assembleDebugAndroidTest` → BUILD SUCCESSFUL.
- Cihazda `am instrument -e pageCount 120 ... PdfPageScaleTest` → `OK (1 test)`; rapor dosyası
  okunur, 120 sayfa ve ilk/son sayfa metin katmanı assert edilir.

**Bitiş:** API'ler testle sabitlendi, test parametreli, 3 koşuluk taban yazıldı.

### Adım 0 sonucu — API doğrulaması (2026-12-06)

`pdfbox-android-2.0.27.0.aar` içindeki `classes.jar` üzerinde `javap` ile doğrulandı:

- `PDFMergerUtility.appendDocument(PDDocument, PDDocument)` — var.
- `PDFMergerUtility.mergeDocuments(MemoryUsageSetting)` ve parametresiz `mergeDocuments()` — var.
- `MemoryUsageSetting.setupMainMemoryOnly/setupTempFileOnly/setupMixed`, `setTempDir(File)` — var.
- `PDDocument(MemoryUsageSetting)`, `PDDocument.load(File, MemoryUsageSetting)`,
  `PDDocument.load(InputStream, MemoryUsageSetting)`, `PDDocument.save(File)` — var.

Sonuç: parçalı yazma + birleştirme yolu ek bağımlılık veya sürüm değişikliği gerektirmiyor.

### Adım 0 sonucu — parametreli taban ölçümü (2026-12-06)

`PdfPageScaleTest`, SM-X920 (Android 16) üzerinde
`-e pageCount 120 -e renderWidthPx 1600 -e runs 3` ile koşuldu; sonuç `OK (1 test)`, 31,3 s.
Kaynak aynı sentetik 120 sayfalık A4 dosya (65 KB); plan kimlik + 10 sayfada döndürme +
1 sayfada kırpma. Her koşu GC ve 300 ms beklemenin ardından başlar.

| Koşu | Dışa aktarma | Sayfa başına | Çıktı | PSS | Native tepe |
| --- | --- | --- | --- | --- | --- |
| 1 | 10.489 ms | 87 ms | 16.120 KB | 128 → 1.760 MB (+1.631 MB) | 1.625 MB |
| 2 | 9.601 ms | 80 ms | 16.120 KB | 117 → 1.762 MB (+1.644 MB) | 1.625 MB |
| 3 | 9.520 ms | 79 ms | 16.120 KB | 135 → 1.762 MB (+1.626 MB) | 1.625 MB |
| **Medyan** | **9.601 ms** | **80 ms** | 16.120 KB | **+1.631 MB** | **1.625 MB** |

Java yığını tepe değeri 108–117 MB (sınır 256 MB, memoryClass 256 MB); native heap tepe
değeri üç koşuda da 1.625 MB.

Yorum: süre ilk ADR ölçümünden (13.751 ms) kısa; fark sıcak önbellek/daemon ve tek koşu yerine
üç koşudan geliyor, eşik iddiası değil. Bellek farkı ilk ölçümle aynı (+1.631 MB / +1.634 MB) ve
native tepe değeri koşular arasında değişmiyor: maliyet sayfa sayısına bağlı ve `PdfDocument`
birikiminden geliyor. Java yığını sınırın altında; risk native tarafta. Bu tablo, planın kabul
ölçütlerinin başlangıç noktasıdır ve test aynı argümanlarla yinelenebilir.

## Adım 1 — Bellek: parçalı (chunked) yazma

Planın çekirdeği. Canvas'a çizme, döndürme/kırpma matrisi ve `PdfInkPainter` yolu değişmez;
yalnızca sayfaların hangi `PdfDocument`'a gittiği ve çıktının nasıl birleştirildiği değişir.

**İş**

1. İlerleme ve iptal geri çağrıları: `onProgress`, `isCancelled`. Uygulamada ayrı bir
   `PdfExportOptions` sınıfı yerine mevcut `write(...)` imzasına varsayılanlı iki parametre
   eklendi; böylece hiçbir çağıran değişmedi. Varsayılanlar bugünkü davranışı korur.
2. Her `chunkPages` sayfa için yeni `PdfDocument`: sayfaları çiz, `writeTo(FileOutputStream)`,
   `close()`. Bitmap zaten sayfa sonunda `recycle()` ediliyor; parça dosyası yazılınca belge
   bellekte bırakılır.
3. Parçaları `PDFMergerUtility` ile nihai PDF'e sırayla birleştir (gerekirse `appendDocument`),
   birleşen parçayı hemen sil. Sayfa sırası korunur; sayfa numarası görselde kullanılmıyor.
4. Varsayılan parça boyu: 4 / 8 / 16 ölçülür, 8 önerilir (≈116 MB native tavan) ve
   `DEFAULT_CHUNK_PAGES` olarak sabitlenir.
5. Yazmadan önce `cacheDir.usableSpace` kontrolü; yetmezse anlaşılır hata (`EXPORT_FAILED`).

**Doğrulama**

- Birim: `chunkRanges(pageCount, chunkPages)` saf fonksiyonu; 0/1/8/120/121 sınır testleri.
- Cihaz: `PdfPageManagementTest` değiştirilmeden yeşil; `chunkPages = 1` ve `2` ile koşan yeni
  `PdfPageWriterChunkTest` çıktı sayfası, boyut, metin katmanı ve sayfa 0 piksel örüntüsünde
  tek parça ile eşdeğerlik arar.
- `PdfSearchableExportTest` yeşil.
- Ölçüm: `PdfPageScaleTest` 120 sayfa × parça {4, 8, 16} + 360 sayfa × seçilen parça.

**Bitiş:** 120 sayfada tepe PSS ≤ 350 MB; 360 sayfada tepe PSS artışı ≤ %20; doğruluk testleri yeşil.

### Adım 1 sonucu — parçalı yazma (2026-12-06)

`PdfPageWriter` sayfaları `DEFAULT_CHUNK_PAGES = 8` kadarlık `PdfDocument`'lara çizip geçici
dosyalara yazıyor; parçalar `PDFMergerUtility.mergeDocuments(setupMixed(64 MB))` ile birleştiriliyor.
Metin katmanı **parça başına** eklenip sonra birleştiriliyor; böylece birleşik PDF hiçbir zaman
byte dizisine alınmıyor. Plan parça boyundan küçükse eski tek belge yolu kullanılıyor.

| Koşul | Süre | Sayfa başına | PSS farkı | Native tepe | Java tepe |
| --- | --- | --- | --- | --- | --- |
| 120 sayfa, parça 4 | 11.124 ms | 92 ms | +113 MB | 79 MB | 64/256 MB |
| **120 sayfa, parça 8** | **10.085 ms** | **84 ms** | **+148 MB** | 134 MB | 67/256 MB |
| 120 sayfa, parça 16 | 10.869 ms | 90 ms | +227 MB | 243 MB | 77/256 MB |
| 360 sayfa, parça 8 | 31.764 ms | 88 ms | +148 MB | 135 MB | 154/256 MB |

- 120 sayfada PSS farkı 1.634 → 148 MB (−%91); 360 sayfada da +148 MB: bellek sayfa sayısından
  bağımsız, 360/120 tepe oranı %104 (hedef ≤ %120).
- Süre sayfa başına 84–92 ms (taban 80 ms); birleştirme ve parça başına katman payı ≈%5–15,
  hedef ≤ 150 ms.
- Çıktı 16.205 KB (taban 16.139 KB, +%0,4); parça başına metin katmanı yazı tipi nesnesi ekliyor.
- Doğruluk: `PdfPageManagementTest` (5 sayfa; döndürme, kırpma, boş sayfa, birleştirme, açıklama,
  metin katmanı) ve `PdfSearchableExportTest` (4 test) yeşil. Yeni `PdfPageWriterChunkTest`, tek
  parça / 1 / 2 sayfalık parçalarda sayfa boyutu, metin katmanı ve **tüm sayfa piksellerinin** aynı
  olduğunu doğruluyor.
- İlk 360 koşusu katmansız çıktı: 49 MB birleşik PDF'e metin katmanı Java yığınında eklenemedi
  (255/256 MB) ve yazıcı hatayı yutup katmansız yazdı. Katman parça başına uygulanınca sorun
  kalktı (Java tepe 154 MB). `PdfPageScaleTest.verifyOutput` de çıktıyı byte dizisi yerine
  dosyadan okuyor.
- Sınır: 4 GB sınıfı cihaz denenmedi; vekil olarak 360 sayfa koşusu kullanıldı.

## Adım 2 — Metin katmanını dosya üzerinden ekle (Adım 1 içinde çözüldü)

Parçalama bitse bile `ByteArrayOutputStream` + `addTextLayer(ByteArray)` deseni çıktı boyutuyla
doğrusal iki kopya üretiyor.

**İş:** `PdfTextLayer`'a dosya tabanlı `addTextLayer(File, File, texts)` ekle
(`PDDocument.load(file)` + `save(file)`); `PdfPageWriter` birleştirme sonrası bu yolu kullansın.
Eski byte API'si testler için korunur. Katman eklenemezse davranış aynı: uyarı logu + katmansız çıktı.

**Durum (2026-12-06):** Ayrı bir dosya API'si gerekmedi. Metin katmanı her parça PDF'ine
(≈1,4 MB) eklenip parçalar sonra birleştiriliyor; bellekte tek bir büyük PDF oluşmuyor. Adım 1
sonucundaki 360 sayfa koşusu katmanın 49 MB çıktıda da eklendiğini gösteriyor. Kaynak metnini
çıkarma yolu (≤ 32 MB byte okuma) aynı kaldı; daha büyük kaynaklar gerekirse yeniden açılır.

**İlk plan doğrulaması:** `PdfPageManagementTest.verifyTextLayer` ve `PdfSearchableExportTest` yeşil;
360 sayfada çıktı 32 MB'ı aşsa da katman eklenir (bugünkü sınır yalnız kaynak okuması için).

## Adım 3 — Render genişliği kararı (koşullu) — kapatıldı, gerekmedi

**Kapı:** Adım 1–2 sonunda 360 sayfada tepe PSS hedefin altındaysa bu adım yapılmaz, 1600 px kalır.

**Sonuç (2026-12-06):** 360 sayfada tepe PSS 280 MB, 120 sayfada 269 MB; oran %104 (hedef ≤ %120).
1600 px varsayılanı değişmedi; bu adım yapılmadı.

**İş:** Varsayılan 1600 → 1200 px (A4'te ≈145 DPI); tek yerden `DEFAULT_RENDER_WIDTH`. Kullanıcıya
ayar eklenmez.

**Doğrulama:** `PdfPageManagementTest` kırpma/açıklama piksel testleri yeşil (bant toleransları
genişlik değişimine dayanıklı mı kontrol edilir); 120 sayfada PSS'in ≈%44, sürenin ≈%30 azaldığı
ölçülür; 8 punto metin ve kırpılmış sayfa okunurluğu elle kontrol edilir.

## Adım 4 — İlerleme göstergesi ve iptal

Bellek işinden sonra, çünkü raporlanacak aşamalar (parça çizimi, birleştirme, metin katmanı) o zaman net.

**İş**

1. `PdfExportProgress(phase, completedPages, totalPages)`; `onProgress` ve `isCancelled` Adım 1'deki
   `PdfExportOptions` üzerinden yazıcıya bağlanır. İptal sayfa sınırında ve aşama geçişlerinde
   kontrol edilir; `PdfExportCancelled` fırlatılır, parça dosyaları `finally`'de silinir.
2. `PdfUiState`: `exportPhase`, `exportDone`, `exportTotal`; `PdfMessage.EXPORT_CANCELLED`;
   `cancelExport()`. SAF akışı kapandıktan sonra yarım dosya `contentResolver.delete(uri)` ile
   silinmeye çalışılır; olmazsa kullanıcıya bilgi verilir ve sınır olarak ADR'ye yazılır.
3. `PdfScreen`: dışa aktarma sırasında kapatılamaz ilerleme kartı — `LinearProgressIndicator`
   (`done/total`), "Sayfa 37 / 120", aşama metni (metin katmanında belirsiz çubuk), **İptal**.
   TR/EN string kaynakları eklenir; diğer düğmeler `exporting` sırasında kapalı kalır.

**Doğrulama**

- Yazıcı cihaz testi: 30 sayfa, `chunkPages = 4`, ilk ilerlemeden sonra `isCancelled = true` →
  `PdfExportCancelled`, değerler artan ve son < toplam, parça dosyası kalmamış.
- İlerleme testi: aynı kaynak iptalsiz → 1..30 tekdüze, son = 30, aşama sırası
  `RENDER → MERGE → TEXT`.
- ViewModel testi: 5 sayfalık gerçek dışa aktarma → `exporting` true→false, `exportDone == exportTotal`,
  `message == EXPORTED`; iptalde `EXPORT_CANCELLED`.
- UI elle: 120 sayfada çubuk akıyor mu, iptal ≤ 1 sn etkili mi, sonrasında düğmeler açılıyor mu.
  Zamanlamaya duyarlı olduğu için otomatik Compose testi eklenmez.

### Adım 4 sonucu — ilerleme ve iptal (2026-12-06)

- Aşamalar ayrıldı: **RENDER** (sayfa başına 1..N), **TEXT** (parça başına), **MERGE**
  (birleştirme öncesi toplam). İptal her sayfa ve aşama sınırında kontrol edilir;
  `PdfExportCancelled` fırlatılır, parçalar `finally`'de silinir ve çıktı akışına hiçbir şey
  yazılmaz.
- `PdfViewModel`: `exportPhase`, `exportDone`, `exportTotal`, `cancelExport()` ve
  `PdfMessage.EXPORT_CANCELLED`. İptalde SAF hedefi `delete(uri)` ile silinmeye çalışılır.
- `PdfScreen`: dışa aktarma sırasında kapatılamaz diyalog — belirgin çubuk ve "Sayfa X / N"
  (RENDER), belirsiz çubuk ve aşama metni (TEXT/MERGE), **İptal** düğmesi. TR/EN metinleri eklendi.
- Cihaz doğrulaması (SM-X920): `PdfExportProgressTest` 2 test (ilerleme 0, 1..30 sırası ve aşama
  sırası; iptalde çıktı 0 bayt, geçici dosya yok), `PdfExportViewModelTest` 2 test (40 sayfa
  `EXPORTED` + RENDER/MERGE aşamaları ve toplam 40; 60 sayfada iptal → `EXPORT_CANCELLED`, hedef
  boş). `PdfPageManagementTest`, `PdfPageWriterChunkTest` ve `PdfSearchableExportTest` (4 test)
  yeşil kaldı.
- Sınırlar: iptal, sürmekte olan tek sayfa render'ını veya birleştirmeyi kesemez; en geç bir
  sayfa/aşama sınırında durur. İptalde SAF sağlayıcısı silmeye izin vermezse boş dosya kalabilir.
  Arayüz kartı elle (ekranda) kontrol edilmedi; zamanlamaya duyarlı olduğu için otomatik Compose
  testi eklenmedi. Yazıcı yeniden düzenlendiği için süre/bellek Adım 5'te yeniden ölçülecek.

## Adım 5 — Cihaz ölçümü, belge ve kapatma

**İş:** Son kodla 120 ve 360 sayfa, 3'er koşu; aşama bazında tepe PSS tablolanır. ADR-0004'e
"Bellek azaltımı ve ilerleme göstergesi — ikinci ölçüm" eklenir (ilk ölçüm silinmez, karşılaştırma
tablosu olur). ROADMAP maddesi ölçülen sayılarla işaretlenir.

**Doğrulama:** `:pdf:testDebugUnitTest` + `:app:assembleDebug` + `:app:assembleDebugAndroidTest`;
cihazda `PdfPageManagementTest`, `PdfSearchableExportTest`, `PdfPageWriterChunkTest`,
`PdfExportCancelTest`, `PdfPageScaleTest`; çıktı 120 ve 360 sayfada harici okuyucuda (Acrobat)
açılıp metin araması denenir.

## Sıra gerekçesi

Bellek önce, ilerleme sonra: ikisi aynı yazma döngüsüne dokunuyor; ilerlemeyi önce yazmak parçalama
sırasında ikinci kez elden geçirmek olurdu. Riskli iş erken ölçümle kapanır, kalan iş düşük riskli UI.

## Riskler ve sınırlar

| Risk | Etki | Azaltma |
| --- | --- | --- |
| Birleştirme süreyi artırır | Orta | Parça başına Flate + birleştirme ölçülür; eşik sayfa başına 150 ms |
| PDFBox birleştirmede hedef belgeyi bellekte tutar | Orta | 360 sayfada ölçülür; aşılırsa `MemoryUsageSetting.setupTempFileOnly()` |
| İptalde SAF çıktı dosyası silinemez | Düşük | `delete(uri)` denenir, olmazsa kullanıcıya bildirilir; sınır ADR'de |
| Geçici parça dosyaları disk doldurur | Düşük | Parça hemen silinir, başlamadan `usableSpace` kontrolü |
| 4 GB sınıfı cihaz denenmedi | Yüksek | 360 sayfa + PSS tavanı vekil ölçüt; sınır açıkça yazılır |

Tahmini iş: Adım 0 yarım gün, 1 → 1–1,5 gün, 2 → yarım gün, 3 → yarım gün (koşullu), 4 → 1 gün,
5 → yarım gün; toplam ≈4–4,5 gün (cihaz koşuları dahil).
