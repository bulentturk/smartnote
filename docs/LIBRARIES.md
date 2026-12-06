# Kütüphaneler ve Lisanslar

Doğrulama tarihi: 2026-12-01. Sürümler resmî kaynaklardan okunmuştur; doğrulanamayanlar açıkça işaretlenmiştir.

## 1. Mürekkep

| Kütüphane | Sürüm | Lisans | Not |
| --- | --- | --- | --- |
| `androidx.ink:ink-*` (Jetpack Ink API) | **1.0.0 kararlı**, 1.1.0-alpha12 (18 Kasım 2026) | Apache-2.0 | Resmî sürüm sayfasından doğrulandı. Islak/kuru mürekkep iki aşamalı model: `InProgressStrokes` (canlı çizim) + `Stroke`/`CanvasStrokeRenderer` (kurumuş mürekkep). Modüller: authoring, brush, geometry, nativeloader, rendering, storage, strokes. |
| minSdk gereksinimi | Ink API için `minSdk 26` | — | Resmî Android geliştirici kılavuzu (2026) `minSdk = 26` diyor; 2024 tanıtım yazısı API 21'den söz ediyordu. **İskelet kurulurken resmî sürüm notlarından yeniden doğrulanacak.** |
| Fırça seçimi | Kararlı 1.0.0 ile başla | — | Stok fırçalar ve `.brush` varlığı yeterli. Programatik özel fırça (`BrushFamily`, `BrushCoat`, `BrushTip`, `BrushPaint`, `BrushBehavior`) gerekiyorsa 1.1.0-alpha'ya geçilir; alfa API değişebilir. |

## 2. El yazısı tanıma

| Kütüphane | Sürüm | Lisans/Şartlar | Not |
| --- | --- | --- | --- |
| ML Kit Digital Ink Recognition | `com.google.mlkit:digital-ink-recognition` **19.0.0** (29 Ağustos 2025) | Google APIs Terms of Service (tescilli, ücretsiz, cihaz üstü) | Resmî model kodları: Türkçe `tr-TR`, İngilizce `en-US`; tanıma tamamen cihazda, model başına ~20 MB, isteğe bağlı indirme. API seviye 23+ ister. 16 KB sayfa destekli sürüm. |
| Alternatif | — | — | MyScript (tescilli, ticari), PaddleOCR tabanlı çözümler (Apache-2.0 ama mobil el yazısı için uygunluk belirsiz). Faz 1 için gerekli değil. |

**Sınır:** ML Kit temel el yazısı API'si matematiksel ifade tanıma sağlamaz; bu ayrı modül olarak değerlendirilir.

## 3. Uygulama altyapısı (sürümler derleme anında sabitlenir)

| Kütüphane | Lisans | Kullanım |
| --- | --- | --- |
| Kotlin, Kotlin Coroutines | Apache-2.0 | Dil ve eşzamanlılık |
| Jetpack Compose (BOM) | Apache-2.0 | UI |
| Room (`androidx.room`) | Apache-2.0 | Veritabanı, FTS3/FTS4 |
| DataStore | Apache-2.0 | Tercihler |
| WorkManager | Apache-2.0 | Arka plan işleri |
| Hilt veya Koin | Apache-2.0 | DI |
| Coil | Apache-2.0 | Görsel yükleme |
| AndroidX SAF / DocumentFile | Apache-2.0 | Dosya erişimi |

## 4. PDF

| Seçenek | Lisans | Değerlendirme |
| --- | --- | --- |
| **PdfBox-Android** (Apache PDFBox tabanlı) | Apache-2.0 | Faz 1 için uygun aday: açma, metin çıkarma, dışa aktarma. Render performansı büyük dosyalarda ölçülmeli. |
| PdfiumAndroid / PdfRenderer (platform) | BSD-3 / platform API | `android.graphics.pdf.PdfRenderer` API 21+; yerleşik, lisans sorunu yok; metin çıkarma sınırlı. Hızlı önizleme için uygun. |
| AndroidPdfViewer | Apache-2.0 | Bakım durumu doğrulanmadı; yeni projede tercih edilmez. |
| iText 7 | **AGPL-3.0 veya ticari** | AGPL kapalı kaynak uygulamada uygun değil; ticari lisans maliyeti raporlanmalı. |
| PSPDFKit / Nutrient | Ticari | İleri düzey PDF düzenleme için en olgun seçenek; ücret ve lisans görüşmesi gerekir. |

**Karar (Faz 1):** Okuma ve üzerine açıklama için açık kaynak + platform `PdfRenderer`; metin çıkarma için PdfBox-Android. **İleri düzey PDF düzenleme (metin/görsel değiştirme) ticari SDK olmadan vaat edilmez.**

**ADR-0004 (2026-12-06):** Ticari SDK satın alınmadı. Sayfa yönetimi `PdfBox-Android` ile yapılır; mevcut metin/görseli değiştirme ertelendi. Aday karşılaştırması, maliyetler ve yeniden değerlendirme tetikleri: [ADR/0004-gelismis-pdf-duzenleme.md](ADR/0004-gelismis-pdf-duzenleme.md).

## 5. SQLite FTS5

Room yalnızca FTS3/FTS4'ü yerleşik destekler. FTS5 gerekirse: paketli SQLite (`sqlite-android`, Apache-2.0) veya NDK ile derlenmiş SQLite. Faz 1'de FTS4 kullanılır; FTS5 ihtiyacı Türkçe tokenizer performansı ölçüldükten sonra değerlendirilir.

## 6. Microsoft To Do / Graph

Microsoft Graph SDK (MIT lisanslı) Faz 3'te değerlendirilir. Faz 1'de yalnızca altyapı (görev modeli + dış ID alanı) hazırlanır; entegrasyon çalışıyor gibi sunulmaz.

## 7. Doğrulanması gerekenler (açık maddeler)

- Ink API 1.0.0 mı 1.1 alfa mı (programatik özel fırça ihtiyacına bağlı) — iskelet aşamasında karar.
- Ink API gerçek minimum API seviyesi (belgeler arasında çelişki var).
- PDF motorunun büyük dosyalarda render süresi.
- ML Kit tanıma doğruluğu: Türkçe karakterler ve teknik terimler.
- Gradle/AGP/Kotlin/Compose sürüm uyumluluğu (derleme anında kilitlenecek).
