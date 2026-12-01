# ADR-0001 — Mürekkep API sürümü ve minSdk

- Durum: **Kabul edildi**
- Tarih: 2026-12-01
- Karar veren: mimari
- İlgili: [../LIBRARIES.md](../LIBRARIES.md), [../PHASE1-PLAN.md](../PHASE1-PLAN.md)

## Bağlam

Faz 1'in çekirdeği düşük gecikmeli, S Pen basıncına duyarlı yazma. İki gerçek seçenek var:

1. **Jetpack Ink API `androidx.ink` 1.0.0 (kararlı).** Olgun, API kırılması beklenmiyor. Islak/kuru mürekkep iki aşamalı model: canlı çizim `InProgressStrokes` ile, kurumuş mürekkep `Stroke` + `CanvasStrokeRenderer` ile. Stok fırçalar ve önceden serileştirilmiş `.brush` varlıkları kullanılabilir. 1.0.0'da fırça serileştirme API'leri `@OptIn(ExperimentalInkCustomBrushApi::class)` gerektirir.
2. **Jetpack Ink API 1.1.0-alpha12 (18 Kasım 2026).** Programatik özel fırça (`BrushFamily`, `BrushCoat`, `BrushTip`, `BrushPaint`, `BrushBehavior`) sağlar; ancak alfa: API adları ve davranış değişebilir.

Faz 1 kalem seti (tükenmez, kurşun, fosforlu, marker) stok fırça aileleriyle karşılanabilir; programatik özel fırça gerektiren kalemler (teknik çizim kalemi, kaligrafi, lazer işaretleyici) Faz 2 kapsamındadır.

Minimum API seviyesinde kaynaklar çelişiyor: 2024 tanıtım yazısı API 21'den söz ediyor, 2026 tarihli resmî Android geliştirici kılavuzu `minSdk = 26` diyor. Çelişki çözülene kadar daha katı olan değer esas alınır.

## Karar

1. **Ink API sürümü: `1.0.0`.** Tüm `androidx.ink:*` modülleri (`ink-authoring`, `ink-brush`, `ink-geometry`, `ink-nativeloader`, `ink-rendering`, `ink-storage`, `ink-strokes`) **tek bir sürüm referansı** ile bağlanır. Modüller arası karışık sürüm yasaktır.
2. **`minSdk = 26`.** ML Kit Digital Ink (23+) ve platform `PdfRenderer` (21+) bu değerin altında kaldığı için ek kısıt getirmez.
3. Programatik özel fırça gerekirse bu ADR değiştirilmez; **ADR-0002** açılır ve 1.1.x'e geçiş tek commit'te, testlerle yapılır.
4. Fırça görünümü önce `.brush` varlıkları + stok fırçalarla kurulur; 1.0.0 sınırları içinde kalınır.

### Araç zinciri (aynı karar kapsamında)

| Kalem | Değer |
| --- | --- |
| JDK | 17 (toolchain + `jvmTarget`) |
| Kotlin | 2.x + `org.jetbrains.kotlin.plugin.compose` |
| AGP | İskelet gününde son kararlı |
| Gradle | AGP'nin desteklediği son kararlı (wrapper ile sabitlenir) |
| compileSdk / targetSdk | İskelet gününde güncel kararlı; `targetSdk = compileSdk` |
| minSdk | **26** |

Kesin sürüm numaraları iskelet gününde resmî uyumluluk tablosundan okunup `gradle/libs.versions.toml` içine yazılır ve bu tabloya işlenir. Tahminle sayı yazılmaz.

## Değerlendirilen alternatifler

| Alternatif | Neden kabul edilmedi |
| --- | --- |
| 1.1.0-alpha12 | Alfa; Faz 1'de gerekmeyen özel fırça API'si için kararlılık riski alınmaz |
| Kendi stroke motorunu yazmak | Düşük gecikme + fırça fizik modeli + render yeniden yazımı; Faz 1 için kapsam dışı |
| Yalnız `Canvas` üzerine elle çizim | Basınç/eğim/yumuşatma ve düşük gecikme elde edilemez; yazma deneyimi ürünün ana vaadi |
| minSdk 21 | Resmî 2026 kılavuzuyla çelişiyor; hedef kitle (Galaxy tabletler) zaten Android 8+ |

## Sonuçlar

**Olumlu**

- Kararlı API; Faz 1 boyunca kırılma riski düşük.
- İki aşamalı ıslak/kuru mürekkep modeli düşük gecikme için doğru mimariyi zaten dayatıyor.
- Android 10 (API 29) ve üzerinde gecikme iyileştirmeleri, Android 14 (API 34) ve üzerinde gelişmiş render olanakları otomatik kullanılır.
- Tek sürüm referansı Gradle çözümlemesinde sürüm çakışması riskini kaldırır.

**Olumsuz / kabul edilen maliyet**

- Android 8.0 altı cihazlar desteklenmez.
- 1.0.0'da fırça serileştirme için `@OptIn(ExperimentalInkCustomBrushApi::class)` gerekir; 1.1.x'te bu anotasyon kullanılmaz (alfa sürümde zaten `@RestrictTo`).
- Programatik özel fırça Faz 2'ye ertelenir; Faz 1 kalem seti stok fırçayla sınırlıdır.
- `.brush` varlık dosyaları ikili (binary) olduğu için kod incelemesinde görünmez; kaynakları `assets/brushes/` altında ve `NOTICE` dosyasında belgelenir.

## Doğrulama adımları (iskelet gününde)

1. Wrapper sonrası: `./gradlew --version` → JDK 17 + seçilen Gradle.
2. Bağımlılık ağacında tek Ink sürümü: `./gradlew :app:dependencies --configuration debugRuntimeClasspath | grep androidx.ink`
3. Ink AAR manifestinde `minSdkVersion` değeri 26 mı, kontrol et.
4. Stok fırça API adlarını resmî `androidx.ink.brush` referansından doğrula; dokümana yanlış isim yazma.
5. M0 derlemesi yeşil ([../PHASE1-PLAN.md](../PHASE1-PLAN.md) §4).

## Yeniden değerlendirme tetikleri

- Faz 1 kalemlerinden biri stok fırçayla istenen görünümü (basınç eğrisi, uç açısı) vermiyor.
- 1.0.0'da bulunmayan bir API zorunlu hale geliyor.
- 1.1.x beta veya kararlı yayınlanıyor.
- Resmî belgeler Ink API'nin gerçek minimum API seviyesini 26'dan farklı gösteriyor.

Bu tetiklerden biri gerçekleşirse karar sessizce değişmez; yeni ADR yazılır.
