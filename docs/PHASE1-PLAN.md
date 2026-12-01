# Faz 1 — Somut Uygulama Planı

Durum: plan (kod henüz yok) · Tarih: 2026-12-01 · Bağlayıcı belge

Her adım **yeşil derleme + yeşil test** ile biter. Adım sırası atlanmaz; sonraki adım kendi testleri geçmeden başlamaz.

---

## 0. Kararlar (özet)

| Konu | Karar | Kaynak |
| --- | --- | --- |
| Mürekkep | `androidx.ink:*` **1.0.0** (tek sürüm ref) | [ADR-0001](ADR/0001-ink-api-ve-minsdk.md) |
| minSdk | **26** | [ADR-0001](ADR/0001-ink-api-ve-minsdk.md) |
| JDK | **17** (toolchain + `jvmTarget`) | AGP gereksinimi |
| Kotlin | **2.x** + `org.jetbrains.kotlin.plugin.compose` | Kotlin 2.0'dan itibaren Compose derleyicisi Kotlin ile birlikte `<br>`(ayrı `composeOptions` sürümü kullanılmaz) |
| AGP / Gradle | İskelet gününde **son kararlı** AGP ve onun desteklediği son kararlı Gradle; sayılar `libs.versions.toml` içinde kilitlenir | Resmî uyumluluk tablosu |
| compileSdk / targetSdk | İskelet günündeki güncel kararlı SDK; `targetSdk = compileSdk` | Resmî sürüm notları |
| Sürüm yönetimi | Tek `gradle/libs.versions.toml`; dinamik sürüm (`+`, `latest.release`) **yasak** | — |
| Wrapper | `gradle-wrapper.jar`, `gradlew`, `gradlew.bat` **commit edilir** | Tekrarlanabilir derleme |

Sayılar tahminle yazılmaz: iskelet gününde resmî kaynaktan okunur, aynı değerler ADR-0001'in araç zinciri tablosuna işlenir.

## 1. Gradle wrapper ve araç zinciri kurulumu

1. Android Studio güncel sürümü + JDK 17 + Android SDK (platform-tools, güncel platform) doğrulanır: `java -version`, `sdkmanager --list`.
2. Wrapper makinede üretilir ve sabitlenir:
   ```bash
   gradle wrapper --gradle-version <SECILEN> --distribution-type bin
   ```
3. `gradle/wrapper/gradle-wrapper.properties` içine `distributionSha256Sum` eklenir.
4. `gradle.properties`: `org.gradle.jvmargs`, `android.useAndroidX=true`, `android.nonTransitiveRClass=true`, `org.gradle.caching=true`, konfigürasyon önbelleği açık.
5. `settings.gradle.kts`: `dependencyResolutionManagement` yalnız `google()` + `mavenCentral()`, `failOnProjectRepos = true`.
6. `local.properties` (SDK yolu) **commit edilmez** (.gitignore'da).

Doğrulama: `./gradlew --version` çıktısı JDK 17 ve seçilen Gradle sürümünü gösterir.

## 2. Modül grafiği

```
:app
 ├── :core:ui        (tema, ortak Compose bileşenleri)
 ├── :core:datastore (tercihler, tema/dil, son konum)
 ├── :core:database  (Room, FTS, DAO)
 │    └── :core:model
 ├── :core:model     (saf Kotlin; Android bağımlılığı yok)
 ├── :ink            (stroke üretimi, ıslak mürekkep, fırça ön ayarları, silgi, seçim)
 ├── :document       (notebook/page/layer deposu ve use case'ler)
 ├── :recognition    (ML Kit sarmalayıcı, model indirme, kuyruk)
 ├── :search         (FTS yazımı/sorgusu, Türkçe normalizasyon)
 ├── :pdf            (açma, render, açıklama katmanı, dışa aktarma)
 ├── :backup         (paket, WorkManager)
 └── :tasks          (Faz 1'de yalnız model + DAO; UI Faz 3)
```

Kurallar: `:core:model` saf Kotlin (JVM testleri hızlı). `:ink` veritabanını, `:pdf` UI'ı bilmez. `:app` dışında hiçbir modül başka bir modülün iç sınıflarını kullanmaz; yalnız `api` olarak açılan tipler paylaşılır.

Gradle derleme sırası bu ağacın tersidir; `:core:model` ilk, `:app` son derlenir.

## 3. Dosya yazma sırası

### S0 — İskelet (hedef: M0)

Oluşturulacak dosyalar:

- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`
- `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat`
- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/kotlin/<paket>/SmartnoteApp.kt`, `MainActivity.kt`, `ui/AppNavHost.kt`, `ui/library/LibraryScreen.kt`
- `app/src/main/res/values/strings.xml` (varsayılan Türkçe), `app/src/main/res/values-en/strings.xml`
- `app/src/main/res/values/themes.xml` (Material 3, açık/koyu/AMOLED/kağıt tonu renk şeması)

Bitti kriteri: `./gradlew :app:assembleDebug` **exit 0** + `./gradlew :app:installDebug` cihazda açılır, boş "Kütüphane" ekranı görünür, logcat'te crash yok.

### S1 — `:core:model`

`StrokePoint.kt`, `Stroke.kt`, `Tool.kt`, `BrushPreset.kt`, `Notebook.kt`, `Page.kt`, `Layer.kt`, `PageTemplate.kt`, `Ids.kt` + `StrokePointCodecTest.kt` (round-trip, basınç/eğim/zaman alanları).

Bitti: `./gradlew :core:model:testDebugUnitTest` exit 0.

### S2 — `:core:database`

`SmartnoteDatabase.kt`, `entity/*.kt` (notebook, page, layer, stroke, recognition_result, search_doc), `dao/*.kt`, `SearchFts.kt` (FTS4), `Migration.kt`, `DatabaseTest.kt` (in-memory Room + FTS yaz/oku/sil).

Bitti: migration testi ve FTS testi geçer.

### S3 — `:core:ui` + navigasyon

`SmartnoteTheme.kt`, `ThemeMode.kt` (açık/koyu/AMOLED/kağıt), `Type.kt`, ortak bileşenler (`NotebookCard`, `EmptyState`, `TopBar`), `AppNavHost` gerçek rotalarla.

Bitti: dört tema ve TR/EN arasında geçiş yapan önizleme/test; `assembleDebug` yeşil.

### S4 — `:document`

`NotebookRepository.kt`, `PageRepository.kt`, `CreateNotebookUseCase.kt`, `CreatePageUseCase.kt`, `ReorderPagesUseCase.kt`, `TrashUseCase.kt` + testler (fake DAO ile).

Bitti: kütüphane ekranı gerçek veritabanından defter listeliyor; defter/sayfa oluşturma ve geri dönüşüm kutusu çalışıyor.

### S5 — `:ink`

`InkSurface.kt` (Compose; ıslak mürekkep + `Stroke` birleşimi), `StrokeCollector.kt` (stylus/parmak ayrımı), `PalmFilter.kt`, `BrushPresets.kt` (tükenmez, kurşun, fosforlu, marker), `EraserController.kt`, `SelectionController.kt` + `PalmFilterTest.kt`, `SelectionBoundsTest.kt`.

Bitti: gerçek cihazda kalemle çizim yapılıyor, avuç içi istenmeyen çizgi bırakmıyor, silme ve geri al çalışıyor. **Emülatörle S Pen basıncı/eğimi doğrulanmaz; "doğrulanmadı" olarak işaretlenir.**

### S6 — `:recognition`

`InkRecognizer.kt` (arayüz), `MlKitRecognizer.kt` (`tr`, `en`), `FakeRecognizer.kt`, `RecognitionQueue.kt` (tek kuyruk, sınırlı eşzamanlılık), `ModelDownloadManager.kt` (`TR_TR`/`EN` indirme + Wi-Fi koşulu).

Bitti: `FakeRecognizer` ile uçtan uca test; gerçek model yalnız cihazda indirilip denenir, sonuç ölçülür.

### S7 — `:search`

`SearchIndexer.kt`, `SearchQuery.kt`, `TurkishNormalizer.kt` (`I/ı`, `İ/i`, `ş/ğ/ç/ö/ü`), `SearchHighlighter.kt` (sayfa + bölge) + `TurkishNormalizerTest.kt`.

Bitti: tanınan metin indeksleniyor, Türkçe kelime bulunuyor, stroke silinince sonuç düşüyor, sonuç doğru sayfayı açıyor.

### S8 — `:pdf`

`PdfDocumentSource.kt` (SAF), `PdfPageRenderer.kt` (platform `PdfRenderer`), `PdfAnnotationLayer.kt` (el yazısı/açıklama), `PdfTextExtractor.kt` (PdfBox-Android), `PdfExport.kt` (tek/seçili/bütün, aranabilir PDF).

Bitti: PDF açılıyor, üzerine el yazısı yazılıyor, dışa aktarılan PDF başka okuyucuda açılıyor.

### S9 — `:backup`

`SmartnotePackage.kt` (manifest + DB + dosyalar, sürüm numaralı), `BackupWorker.kt`, `RestoreUseCase.kt` + test (yedekle → sil → geri yükle → içerik aynı).

### S10 — `:capture`

`QuickNoteActivity.kt`, `QuickNoteWidget.kt` (Glance), `ShareReceiver.kt` (ACTION_SEND), `InboxUseCase.kt`.

---

## 4. İlk derleme kilometre taşı — M0

**M0 = iskeletin gerçek cihazda açılması.** Hedef tarih değil, koşullar:

1. `./gradlew :app:assembleDebug` → exit 0
2. `./gradlew :app:testDebugUnitTest` → exit 0 (S0'da boş test seti kabul)
3. `./gradlew :app:installDebug` → cihazda açılıyor
4. Uygulama adı, tema ve boş Kütüphane ekranı görünüyor; logcat'te `FATAL EXCEPTION` yok
5. Üretilen APK yolu ve boyutu `docs/PHASE1-PLAN.md` sonuna "M0 kanıtı" olarak işlenir

**M0 geçmeden S1 başlamaz.**

## 5. Test planı

| Tür | Nerede | Ne |
| --- | --- | --- |
| Birim (JVM) | `:core:model`, `:document`, `:search` | stroke codec round-trip, Türkçe normalizasyon, repo kuralları |
| Room | `:core:database` | migration, FTS yaz/oku/sil |
| Enstrümantasyon | `:app` | açılış, kütüphane listesi |
| Gerçek cihaz (elle) | tablet + S Pen | çizim gecikmesi, palm rejection, basınç/eğim, silgi, PDF dışa aktarma |
| Çökme kurtarma | cihaz | yazarken zorla kapat → açılışta veri duruyor mu |

Ölçüm olmadan "hızlı" denmez; tüm performans iddiaları [ARCHITECTURE.md](ARCHITECTURE.md) §6 tablosuna ölçümle yazılır.

## 6. Faz 1'de yapılmayacaklar

Senkronizasyon, AI modülü, ileri düzey PDF metin/görsel düzenleme, bilgi grafiği, ses-yazı senkronizasyonu, Microsoft To Do entegrasyonu, katman UI'ı, mühendislik araçları. Hiçbiri için sahte buton veya işlevsiz ekran bırakılmaz.
