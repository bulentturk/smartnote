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
| JDK | **17** (toolchain + `jvmTarget`); Gradle 9.9.3 JVM 17–27 üzerinde çalışır |
| Kotlin | **2.4.21** (8 Ekim 2026) + `org.jetbrains.kotlin.plugin.compose` |
| AGP | **9.5.3** (9.5 hattı; en az Gradle 9.6.0, en yüksek API 37) |
| Gradle | **9.9.3** (27 Kasım 2026; wrapper ile sabitlenir) |
| compileSdk / targetSdk | **37** (Android 17, kararlı 16 Haziran 2026); `targetSdk = compileSdk` |
| minSdk | **26** |

Sayılar 2026-12-01'de resmî kaynaklardan doğrulandı: [AGP 9.5 sürüm notları](https://developer.android.com/build/releases/agp-9-5-0-release-notes) (en az Gradle 9.6.0, en yüksek API 37, JDK 17), [AGP API referansı](https://developer.android.com/reference/tools/gradle-api) (güncel kararlı 9.5.3), [Gradle sürümleri](https://gradle.org/releases) (9.9.3, 27 Kasım 2026), [Gradle uyumluluk matrisi](https://docs.gradle.org/current/userguide/compatibility.html) (JVM 17–27) ve [Kotlin sürümleri](https://kotlinlang.org/docs/releases.html) (2.4.21, 8 Ekim 2026). Tek doğruluk kaynağı `gradle/libs.versions.toml`'dur; bu tablo onunla aynı tutulur.

### Yerel iskelet ile fark (2026-12-01)

Depodaki ilk iskelet, **kurulu araç zincirine** göre üretildi ve yeşil derlendi. Fark bilinçlidir ve gizlenmez:

| Kalem | Tablodaki hedef | İskelette kilitli | Neden |
| --- | --- | --- | --- |
| AGP | 9.5.3 | **8.13.0** | AGP 9.5 en az Gradle 9.6.0 ister; makinede Gradle 8.13 var |
| Gradle | 9.9.3 | **8.13** | Gradle 9.9.3 indirmesi ve yükseltme ayrı adım (S0B) |
| Kotlin | 2.4.21 | **2.1.20** | AGP 8.13.0 ile uyumlu, o gün doğrulanmış eşleşme |
| compileSdk / targetSdk | 37 | **36** | Makinede yalnız `platforms;android-36` kurulu |
| minSdk | 26 | **26** | Aynı |

Hedef sürümlere geçiş tek adımda yapılır: `platforms;android-37` kurulumu, wrapper 9.9.3, AGP 9.5.3, Kotlin 2.4.21 ve API 37 ([../PHASE1-PLAN.md](../PHASE1-PLAN.md) §3, **S0B**). Yükseltme tamamlanmadan hiçbir belge "API 37 üzerinde derlendi" demez.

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

## Doğrulama adımları

1. Wrapper sonrası: `./gradlew --version` → JDK 17 + seçilen Gradle.
2. Bağımlılık ağacında tek Ink sürümü: `./gradlew :app:dependencies --configuration debugRuntimeClasspath | grep androidx.ink`
3. Ink AAR manifestinde `minSdkVersion` değeri 26 mı, kontrol et.
4. Stok fırça API adlarını resmî `androidx.ink.brush` referansından doğrula; dokümana yanlış isim yazma.
5. M0 derlemesi yeşil ([../PHASE1-PLAN.md](../PHASE1-PLAN.md) §4).

### Doğrulama sonuçları (2026-12-01, yerel iskelet)

| Adım | Sonuç |
| --- | --- |
| `./gradlew --version` | Gradle **8.13**, JVM **21** (Android Studio JBR). Sistemdeki JDK 25 Gradle 8.13 ile çalışmadığı için kullanılmadı; `sourceCompatibility` / `jvmTarget` **17**. |
| `:app:assembleDebug` | **exit 0**, 37 görev, ~1 dk 9 sn, APK **8.9 MB** (`app/build/outputs/apk/debug/app-debug.apk`) |
| Bağımlılık ağacında tek Ink sürümü | Henüz uygulanmadı — Ink bağımlılığı **S5**'te eklenir |
| Ink AAR `minSdkVersion` = 26 | **Doğrulanmadı** — bağımlılık eklenince kontrol edilecek |
| M0 (cihazda açılış) | **Açık** — bağlı cihaz/emülatör yok (`adb devices` boş) |

## Yeniden değerlendirme tetikleri

- Faz 1 kalemlerinden biri stok fırçayla istenen görünümü (basınç eğrisi, uç açısı) vermiyor.
- 1.0.0'da bulunmayan bir API zorunlu hale geliyor.
- 1.1.x beta veya kararlı yayınlanıyor.
- Resmî belgeler Ink API'nin gerçek minimum API seviyesini 26'dan farklı gösteriyor.

Bu tetiklerden biri gerçekleşirse karar sessizce değişmez; yeni ADR yazılır.
