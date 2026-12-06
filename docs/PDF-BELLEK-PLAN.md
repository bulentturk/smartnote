# PDF — 100+ sayfada bellek azaltımı ve ilerleme göstergesi: uygulama planı

Durum: Adım 0 tamam (2026-12-06), Adım 1 sırada · Bağlı karar: [ADR-0004](ADR/0004-gelismis-pdf-duzenleme.md) · Yol haritası: [ROADMAP](../ROADMAP.md) Faz 2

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

1. `PdfExportOptions` data class'ı: `renderWidthPx`, `chunkPages`, `tempDir`, `onProgress`,
   `isCancelled`. Varsayılanlar bugünkü davranışı korur; testler "tek parça" modunu kullanabilir.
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

## Adım 2 — Metin katmanını dosya üzerinden ekle

Parçalama bitse bile `ByteArrayOutputStream` + `addTextLayer(ByteArray)` deseni çıktı boyutuyla
doğrusal iki kopya üretiyor.

**İş:** `PdfTextLayer`'a dosya tabanlı `addTextLayer(File, File, texts)` ekle
(`PDDocument.load(file)` + `save(file)`); `PdfPageWriter` birleştirme sonrası bu yolu kullansın.
Eski byte API'si testler için korunur. Katman eklenemezse davranış aynı: uyarı logu + katmansız çıktı.

**Doğrulama:** `PdfPageManagementTest.verifyTextLayer` ve `PdfSearchableExportTest` yeşil; ölçümde
"metin katmanı" aşaması ayrı raporlanır ve önceki aşamayla çakışmadığı görülür; 360 sayfada çıktı
32 MB'ı aşsa da katman eklenir (bugünkü sınır yalnız kaynak okuması için).

## Adım 3 — Render genişliği kararı (koşullu)

**Kapı:** Adım 1–2 sonunda 360 sayfada tepe PSS hedefin altındaysa bu adım yapılmaz, 1600 px kalır.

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
