# Faz 1 — Somut Uygulama Planı

Durum: S1–S11 çekirdeği tamamlandı (kod var) · Tarih: 2026-12-02 · Bağlayıcı belge

Her adım **yeşil derleme + yeşil test** ile biter. Adım sırası atlanmaz; sonraki adım kendi testleri geçmeden başlamaz.

---

## 0. Kararlar (özet)

| Konu | Karar | Kaynak |
| --- | --- | --- |
| Mürekkep | `androidx.ink:*` **1.0.0** (tek sürüm ref) | [ADR-0001](ADR/0001-ink-api-ve-minsdk.md) |
| minSdk | **26** | [ADR-0001](ADR/0001-ink-api-ve-minsdk.md) |
| JDK | **17** (toolchain + `jvmTarget`) | AGP 9.5 gereksinimi; Gradle 9.9.3 JVM 17–27 çalıştırır |
| Kotlin | **2.4.21** (8 Ekim 2026) + `org.jetbrains.kotlin.plugin.compose` | Kotlin 2.0'dan itibaren Compose derleyicisi Kotlin ile birlikte gelir; ayrı `composeOptions` sürümü kullanılmaz |
| AGP / Gradle | **AGP 9.5.3** + **Gradle 9.9.3** (AGP 9.5 en az Gradle 9.6.0 ister); sayılar `libs.versions.toml` içinde kilitlenir | Resmî sürüm notları, 2026-12-01 |
| compileSdk / targetSdk | **37** (Android 17); `targetSdk = compileSdk` | Resmî sürüm notları, 2026-12-01 |
| Sürüm yönetimi | Tek `gradle/libs.versions.toml`; dinamik sürüm (`+`, `latest.release`) **yasak** | — |
| Wrapper | `gradle-wrapper.jar`, `gradlew`, `gradlew.bat` **commit edilir** | Tekrarlanabilir derleme |

Sayılar 2026-12-01'de resmî kaynaklardan doğrulandı: [AGP 9.5 sürüm notları](https://developer.android.com/build/releases/agp-9-5-0-release-notes), [AGP API referansı](https://developer.android.com/reference/tools/gradle-api), [Gradle sürümleri](https://gradle.org/releases), [Gradle uyumluluk matrisi](https://docs.gradle.org/current/userguide/compatibility.html), [Kotlin sürümleri](https://kotlinlang.org/docs/releases.html). Aynı değerler [ADR-0001](ADR/0001-ink-api-ve-minsdk.md) araç zinciri tablosuna işlenmiştir.

Depodaki iskelet ise **kurulu** araç zincirine göre AGP 8.13.0 / Gradle 8.13 / Kotlin 2.1.20 / compileSdk 36 ile kilitli ve yeşil derlendi (makinede yalnız `platforms;android-36` kurulu). Hedef sürümlere geçiş §3'teki **S0B** adımıdır; yükseltme yapılmadan hiçbir belge "API 37 üzerinde derlendi" demez.

## 1. Gradle wrapper ve araç zinciri kurulumu

1. Android Studio güncel sürümü + JDK 17 + Android SDK (platform-tools, güncel platform) doğrulanır: `java -version`, `sdkmanager --list`. Bu makinede kurulu platform `android-36`; hedef API 37 için S0B.
2. Wrapper makinede üretilir ve sabitlenir:
   ```bash
   gradle wrapper --gradle-version <SECILEN> --distribution-type bin
   ```
3. `gradle/wrapper/gradle-wrapper.properties` içine `distributionSha256Sum` eklenir.
4. `gradle.properties`: `org.gradle.jvmargs`, `android.useAndroidX=true`, `android.nonTransitiveRClass=true`, `org.gradle.caching=true`, konfigürasyon önbelleği açık.
5. `settings.gradle.kts`: `dependencyResolutionManagement` yalnız `google()` + `mavenCentral()`, `failOnProjectRepos = true`.
6. `local.properties` (SDK yolu) **commit edilmez** (`.gitignore` içinde).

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
- `app/src/main/res/values/themes.xml` (Material 3; açık/koyu/AMOLED/kağıt tonu renk şeması)

Bitti kriteri: `./gradlew :app:assembleDebug` **exit 0** + `./gradlew :app:installDebug` cihazda açılır, boş "Kütüphane" ekranı görünür, logcat'te crash yok.

### S0B — Araç zinciri hizalaması (koşullu, S1'den önce)

İskelet kurulu araç zinciriyle (AGP 8.13.0 / Gradle 8.13 / Kotlin 2.1.20 / compileSdk 36) üretildi ve yeşil derlendi. §0 tablosundaki hedef sürümlere geçiş tek adımda yapılır:

1. `sdkmanager "platforms;android-37" "build-tools;36.0.0"` (SDK klasörüne yazar; yönetici yetkisi gerekmez).
2. `./gradlew :wrapper --gradle-version 9.9.3 --distribution-type bin` + `gradle-wrapper.properties` içine `distributionSha256Sum`.
3. `gradle/libs.versions.toml`: `agp = "9.5.3"`, `kotlin = "2.4.21"` (Compose eklentisi aynı sürüm).
4. `compileSdk = 37`, `targetSdk = 37`; `sourceCompatibility` / `jvmTarget` **17** kalır.
5. `./gradlew :app:assembleDebug` ve `./gradlew :app:testDebugUnitTest` yeşil olmadan yükseltme commit'lenmez.

Bitti: `./gradlew --version` → Gradle 9.9.3; derleme API 37 ile yeşil; `libs.versions.toml` ile §0 tablosu ve ADR-0001 birebir aynı. Yükseltme yapılmadığı sürece belgelerde "API 37" yalnız **hedef** olarak geçer.

### S1 — `:core:model`

`StrokePoint.kt`, `Stroke.kt`, `Tool.kt`, `BrushPreset.kt`, `Notebook.kt`, `Page.kt`, `Layer.kt`, `PageTemplate.kt`, `Ids.kt` + `StrokePointCodecTest.kt` (round-trip; basınç/eğim/zaman alanları).

Bitti: `./gradlew :core:model:test` exit 0 — **tamamlandı** (14 test, 0 hata, 2026-12-02). Bu makinede proje yolu ASCII dışı olduğu için testler `-Dorg.gradle.jvmargs="-Xmx2048m -Dfile.encoding=windows-1254"` ile koşulur (gradle/gradle#30304; kalıcı çözüm S0B).

### S2 — `:core:database`

`SmartnoteDatabase.kt`, `entity/*.kt` (notebook, page, layer, stroke, recognition_result, search_doc), `dao/*.kt`, `SearchFts.kt` (FTS4), `Migration.kt`, `DatabaseTest.kt` (in-memory Room + FTS yaz/oku/sil).

Bitti: migration testi ve FTS testi geçer — **tamamlandı** (2026-12-02): `:core:database` modülü, Room 2.8.5 + KSP 2.1.20-2.0.1, şema v2 (`notebook`, `page`, `layer`, `stroke`, `recognition_result`, `search_doc`, `search_fts` FTS4/unicode61), `MIGRATION_1_2`, şema JSON'u `core/database/schemas/` altında. Testler `./gradlew :core:database:connectedDebugAndroidTest` ile gerçek cihazda koşulur (SM-X920, Android 16): 12 test, 0 hata. Göç testi `MigrationTestHelper` ile Room'un kendi şema doğrulamasını kullanır: v1 şeması `schemas/…/1.json` (v1 veritabanı sınıfından bir kez üretilip depoya konuldu), göç sonucu `2.json` ile karşılaştırılır; göçteki sütun adı bilerek bozulduğunda testin `Migration didn't properly handle: notebook` ile düştüğü doğrulandı. FTS satır çakışması için iki arama kaydı ekleyen test eklendi: Room `nullif(?, 0)` ürettiği için 0 rowid → NULL olup SQLite yeni satır atıyor, kayıtlar birbirini ezmiyor. Enum'lar veritabanına `storageKey` ile ('paged', 'ballpoint') yazılır; Room'un varsayılan enum dönüşümü belgedeki biçimle uyuşmadığı için `Converters` içinde özel dönüştürücü eklendi. DAO'lar bloklayıcıdır; çağıran katman `Dispatchers.IO` kullanmalıdır (ARCHITECTURE §5).

### S3 — `:core:ui` + navigasyon

`SmartnoteTheme.kt`, `ThemeMode.kt` (açık/koyu/AMOLED/kağıt), `Type.kt`, ortak bileşenler (`NotebookCard`, `EmptyState`, `TopBar`), `AppNavHost` gerçek rotalarla.

Bitti: dört tema ve TR/EN arasında geçiş; `assembleDebug` yeşil — **tamamlandı** (2026-12-02): `:core:ui` modülünde `ThemeMode` (LIGHT/DARK/AMOLED/PAPER) ve her mod için ayrı `ColorScheme`, serif başlıklı `SmartnoteTypography`, `SmartnoteTopBar`/`EmptyState`/`NotebookCard` bileşenleri ve `ProvideAppLanguage` (yeniden oluşturmadan yerelleştirilmiş `Context`/`Configuration` sağlar). `:app` içinde gerçek rotalar: `library` (başlangıç) ve `settings`; tema/dil seçimi `SharedPreferences` (`AppSettings`) ile kalıcı, `:core:datastore` modülü geldiğinde taşınacak. Doğrulama `./gradlew :app:connectedDebugAndroidTest` (SM-X920): 5 test, 0 hata — açılış, gezinme + geri, tema seçiminin uygulanması ve kaydı, dil değişiminin metinleri çevirmesi, varsayılan Türkçe açılış. Not: tema *renkleri* piksel düzeyinde değil, seçili durum ve kalıcılık üzerinden doğrulandı.

### S4 — `:document`

`NotebookRepository.kt`, `PageRepository.kt`, `CreateNotebookUseCase.kt`, `CreatePageUseCase.kt`, `ReorderPagesUseCase.kt`, `TrashUseCase.kt` + testler (fake DAO ile).

Bitti: kütüphane ekranı gerçek veritabanından defter listeliyor; defter/sayfa oluşturma ve geri dönüşüm kutusu çalışıyor — **tamamlandı** (2026-12-02).

Yeni `:document` modülü `:core:model` + `:core:database` üzerine kuruldu: `NotebookRepository` (görünen/çöp listeleri, sayfa sayısıyla birlikte `NotebookSummary`, yeniden adlandırma, çöp, geri yükleme, kalıcı silme), `PageRepository` (sayfa listesi, yeni sayfa + varsayılan katman, `nextPosition` ile sona ekleme, sıralama), `CreateNotebookUseCase` (defter + `Blank` şablonlu ilk sayfa + katman; boş başlık reddedilir), `CreatePageUseCase`, `ReorderPagesUseCase` (sıralama defterin **tüm** sayfalarını içermek zorunda), `TrashUseCase`. Depolar bloklayıcıdır; `:app` içinde tüm çağrılar `Dispatchers.IO` üzerinde yapılır (ARCHITECTURE §5). `:core:database` tarafına `restoreFromTrash`, `countByNotebook`, `updatePosition` sorguları eklendi; `SmartnoteDatabase` genel API'de `RoomDatabase`'i miras aldığı için `room-runtime` bağımlılığı `api`'ye çevrildi. Ayrıca yalnızca test temizliğinde kullanılan `deleteAll()` eklendi.

`:app` tarafında `DatabaseProvider` (tek Room örneği) ve `DocumentContainer`, `LibraryViewModel`/`TrashViewModel`; kütüphane artık gerçek veriye bağlı: ızgara liste, çoğul kaynakla sayfa sayısı, `+` ile defter oluşturma diyaloğu (boş başlıkta "Oluştur" pasif), karttan "Çöpe taşı", üst çubuktan yeni `trash` rotasına gidiş ve "Geri yükle". Kütüphane `ON_RESUME`'da yenilenir; çöpten dönüşte liste kendiliğinden güncellenir (bu, ilk test koşusunda yakalanan gerçek bir hataydı ve düzeltildi).

Doğrulama (SM-X920, Android 16): `:document` 7 JVM testi (bellekte tutan fake DAO'larla: defter+ilk sayfa+katman, boş başlık reddi, çöp/geri yükleme, sayfa ekleme, sıralama, eksik liste reddi, kalıcı silme) 0 hata; `:app` 8 enstrümantasyon testi 0 hata (açılış, gezinme, tema, dil, varsayılan Türkçe, defter oluşturma ve listede görünme, boş başlıkta oluşturmanın pasif olması, çöpe taşıma → geri dönüşüm kutusu → geri yükleme); `:core:model` 14, `:core:database` 12 test yine yeşil; `assembleDebug` yeşil.

Sınırlar: defter açma (sayfa düzenleyici) S5'e ait olduğu için kartlar tıklanabilir değildir; kalıcı silme use case'i hazır ama arayüzde sunulmadı (yanlışlıkla veri kaybını önlemek için onay akışıyla birlikte sonraki adımda ele alınacak). Liste güncellemesi Flow yerine sorgu sonrası yenileme + `ON_RESUME` ile yapılır; `:core:datastore`/Flow tabanlı gözlem S5'te değerlendirilecek. Arayüz yerleşimi (ızgara ölçüleri, diyalog görünümü) ekran görüntüsüyle incelenmedi.

### S5 — `:ink`

`InkSurface.kt` (Compose; ıslak mürekkep çizimi + biten çizimin `Stroke`'a dönüşmesi), `PalmFilter.kt` (kalem/parmak ayrımı ve avuç içi reddi), `StrokeBuilder.kt` (örnek → `StrokePoint` dönüşümü), `InkInput.kt` (`PointerTool`, `InkSample`) + `PalmFilterTest.kt`, `StrokeBuilderTest.kt`. `:document` tarafında `StrokeRepository` (kaydet, oku, `nextZ`, geri al) ve `PageRepository.defaultLayer`. `:app` tarafında `PageEditorScreen` + `EditorViewModel` ve `editor/{notebookId}` rotası; kütüphane kartı artık defteri açar.

**Araç kararı (S5, 2026-12-02):** Yakalama ve ıslak mürekkep çizimi Compose `pointerInput` + `Canvas` ile yapıldı, `androidx.ink` bu adımda kullanılmadı. Gerekçe: (1) kalıcı biçim bizim vektörel nokta kodekimiz (kodek v1, 14 bayt/nokta); Ink'in stroke nesnesi mesh/fırça tabanlı olduğu için yine nokta toplamamız gerekiyor, Ink yalnız çizim katmanı ekliyordu; (2) Ink'in tahminli (predicted) ıslak mürekkep ve gelişmiş silgi boru hattı ölçüm gerektiriyor ve bu adımın kapsamı yakalama + kayıt. `androidx.ink:ink-authoring:1.0.0` Google Maven'de mevcut (doğrulandı); ADR-0001'deki hedef korunuyor, Ink'e geçiş gecikme ölçümüyle ayrı adımda yapılacak.

Bitti: gerçek cihazda kalemle çizim yapılıyor, çizim vektörel olarak kaydediliyor, uygulama kapanıp açılınca geri geliyor, geri alma ve avuç içi reddi kuralları çalışıyor — **kısmen tamamlandı** (2026-12-02).

Doğrulananlar: `:ink` 14 JVM testi (avuç içi reddi: kalem aşağıdayken parmak yok sayılır, kalem kalktıktan sonra 1,5 sn pencere, pencere sonrası parmak çizimi, bilinmeyen araç, sıfırlama; toplayıcı: basınç `0..65535`, eğim `-127..127`, göreli zaman ve `UInt16` kırpma, tek dokunuş → tek noktalı stroke); `:document` 11 JVM testi (`StrokeRepository`: kaydet/oku, `nextZ`, geri al, geri alınan kaydın silinmeyip işaretlenmesi); `:app` 10 enstrümantasyon testi (SM-X920) — bunlardan ikisi yeni: parmak sürüklemesiyle çizim kaydedilip "1 çizgi" görünüyor ve defter kapatılıp yeniden açıldığında çizgi duruyor; iki çizimden sonra "Geri al" sayıyı 1'e düşürüyor. `:core:database` 12, `:core:model` 14 test yine yeşil; `assembleDebug` yeşil.

Sınırlar (dürüstçe):
- **Silgi ve seçim bu adımda yok.** `EraserController`/`SelectionController`/`BrushPresets` dosyaları oluşturulmadı; arayüzde karşılığı olmayan düğme bırakılmadı. Ön ayarlar `:core:model`deki `BrushPreset` ile hazır, düzenleyici şimdilik tükenmez kalem kullanıyor; araç seçici sonraki adımda.
- **Eğim (tilt) yakalanmıyor:** Compose `PointerInputChange` eğim eksenini vermiyor; kodek ve toplayıcı eğim alanını destekliyor ama şu an 0 yazılıyor. Gerçek eğim için `MotionEvent` (`AXIS_TILT`) tabanlı yakalama gerekir.
- **S Pen basıncı ve avuç içi reddi gerçek kalemle doğrulanmadı.** Testler parmak (dokunma) girdisiyle ve birim testleriyle koştu; S Pen basınç eğrisi, hover ve gerçek avuç içi davranışı "doğrulanmadı" durumundadır.
- Gecikme ölçülmedi; "düşük gecikmeli" iddiası yok. Islak mürekkep, her hareket olayında canlı nokta listesinin yeniden çizilmesiyle yapılıyor (ölçüm yapılmadan performans iddiası yazılmaz).
- Sayfa koordinatları yüzey pikselidir; yakınlaştırma/kaydırma ve sayfa boyutu eşlemesi sonraki adımdadır. Çizim sayfaya sığmazsa taşan kısım kaydedilir ama görünmez.

### S6 — `:recognition`

`RecognitionModels.kt` (`InkRecognizer` arayüzü, dil/istek/sonuç tipleri), `InkMapper.kt` (stroke → ML Kit girdisi), `MlKitRecognizer.kt` (`tr-TR`, `en-US`), `FakeRecognizer.kt`, `RecognitionQueue.kt` (tek kuyruk, sınırlı eşzamanlılık), `MlKitModelStore.kt` + `ModelDownload.kt` (model indirme/silme + Wi-Fi koşulu).

Bitti: `FakeRecognizer` ile uçtan uca test; gerçek model yalnız cihazda indirilip denenir, sonuç ölçülür — **tamamlandı** (2026-12-02, gerçek model indirmesi ve tanıması cihazda denenmedi).

`:recognition` modülü `com.google.mlkit:digital-ink-recognition:19.0.0` ile kuruldu (16 KB sayfa destekli 29 Ağustos 2025 sürümü); model kodları resmî listeden doğrulandı: Türkçe `tr-TR`, İngilizce `en-US`. `InkMapper` kayıtlı vektörel stroke'ları `z` sırasıyla ML Kit girdisine çevirir ve zaman damgalarını çizimler arasında kümülatif/monoton üretir (`STROKE_GAP_MS`; her stroke'un `t` değeri kendi içinde göreli olduğu için doğrudan kullanılsa zaman geriye sıçrıyordu); `RecognitionContext` için zorunlu olan `preContext` boş verilir; `MlKitRecognizer` model indirilmemişse ağa çıkmadan `ModelMissing` döner, yazma alanını sayfa sınır kutusundan verir ve sonucu aday listesiyle yayınlar. `RecognitionQueue` tek kuyruk ve varsayılan 1 eşzamanlılıkla çalışır; `MlKitModelStore` modelleri `RemoteModelManager` ile indirir, durumunu sorar ve siler, Wi-Fi koşulunu hem `DownloadConditions.requireWifi()` hem de `ConnectivityManager` denetimiyle uygular. `RecognitionRepository` sonuçları `recognition_result` tablosuna yazar. Düzenleyicide **Tanı** düğmesi sayfa mürekkebini tanır, metni cihazda saklar ve kartta gösterir; uygulama kapanıp açılınca sonuç geri gelir. Ayarlar > **El yazısı tanıma** bölümü TR/EN model durumunu, indirme/silme ve "yalnızca Wi-Fi" seçeneğini sunar.

Doğrulama: `:recognition` 13 JVM testi (eşleme/sınır kutusu, sahte tanıyıcı, kuyruk sırası/eşzamanlılık sınırı/hata, dil kodları), `:document` 14 (3 yeni tanıma deposu testi), `:core:model` 14 — toplam 41 birim testi; SM-X920'de `:app` 13 enstrümantasyon testi (yeni: sahte tanıyıcıyla çizim → **Tanı** → metin → defter kapatılıp açılınca metin duruyor; boş sayfada düğme pasif; ayarlarda model bölümü) ve `:core:database` 12 testi yeşil; `assembleDebug` yeşil.

Sınırlar (dürüstçe): otomatik test setinde ağa bağlı test yoktur ve uçtan uca akış `FakeRecognizer` iledir; buna ek olarak 2026-12-02'de SM-X920'de tr-TR modeli Wi-Fi üzerinden indirildi ve sentetik "H" çizimi gerçek ML Kit ile "H" olarak tanındı (aday listesinin ilki, güven skoru metin modelinde `null`). Türkçe tanıma doğruluğu, kullanıcı düzeltmesi (`recognition_result.is_user_edited` alanı hazır, arayüzü yok), çok satırlı sayfa için yazma alanı ipucu ve tanıma gecikmesi ölçülmedi. Dil, arayüz dilinden seçilir (TR→`tr-TR`, EN→`en-US`); ayrı el yazısı dili seçici sonraki adımdadır.

### S7 — `:search`

`SearchIndexer.kt`, `FtsQuery.kt`, `TurkishNormalizer.kt` (`I/ı`, `İ/i`, `ş/ğ/ç/ö/ü`), `SearchEngine.kt`, `SearchHighlighter.kt` (sayfa + bölge), `SearchModels.kt`, `SearchRegionCodec.kt` + `TurkishNormalizerTest.kt`.

Bitti: tanınan metin indeksleniyor, Türkçe kelime bulunuyor, geri alma ile son çizim silinince sonuç düşüyor, sonuç doğru sayfayı açıyor — **tamamlandı** (2026-12-02).

`:search` modülü v2 şemasındaki `search_fts` (FTS4/unicode61) ve `search_doc` tablolarını kullanır; şema değişikliği gerekmedi, `SearchDao`'ya `docByFtsRowId` ve `deleteDocById` sorguları eklendi. `TurkishNormalizer` metni ve sorguyu indeksten önce normalleştirir: `I→ı`, `İ→i`, ardından `Locale.ROOT` küçültmesi; `Ş/Ğ/Ç/Ö/Ü` doğru küçülür, boşluklar tek boşluğa iner. `FtsQuery` her terimi tırnaklı önek (`"fizik"*`) olarak kurar; terimler yalnız harf/rakam olduğu için FTS işleçleri sorguya girmez. `SearchIndexer` gövdeyi normalleştirir, boş metni indekslemez ve aynı sayfanın **kaynak başına** tek belgesini tutar (yeni tanıma eskiyi siler, diğer kaynaklar kalır). `SearchEngine` sonuçları sayfa/kaynak/bölgeye çevirir; `SearchHighlighter` eşleşme çevresinden parça ve vurgu aralıkları üretir. Düzenleyici tanıma sonucunu kaydettikten sonra metni mürekkebin sınır kutusuyla indeksler; geri alma tanıma kaydını ve mürekkep arama belgesini siler. Kütüphanedeki **Arama** ekranı sorguyu çalıştırır, sonuç kartında defter/sayfa ve vurgulu parçayı gösterir; karta dokununca ilgili sayfa `pageId`/`bbox` rota argümanlarıyla açılır ve bölge mürekkebin üzerine çerçeveyle çizilir.

Doğrulama: `:search` 19 JVM testi (I/ı–İ/i ve boşluk normalizasyonu, terim sınırı, FTS önek/tırnak kaçırma, parça/vurgu kaydırma, normalize indeksleme, kaynak bazlı yenileme, sayfa silme, sorgu/sonuç eşlemesi ve limit), `:document` 15 (tanıma deposuna silme testi eklendi), `:recognition` 15, `:core:model` 14 — toplam 63 birim testi; SM-X920'de `:app` 15 enstrümantasyon testi (yeni: tanı → büyük harfle arama → sonuç → doğru sayfa + bölge çerçevesi; geri alma → arama sonucu düşüyor) ve `:core:database` 12 testi yeşil; `assembleDebug` yeşil.

Sınırlar (dürüstçe): yalnız `ink` kaynağı indeksleniyor; klavye/PDF/tag kaynakları için API hazır ama bağlanmadı. Arama yazarken otomatik değil, **Ara** ile çalışır; gövdeleme (stemming) ve yazım hatası toleransı yok, yalnız önek eşlemesi var. Bölge vurgusu mürekkebin tamamının sınır kutusudur, kelime düzeyinde bbox değildir. Silgi/seçim henüz olmadığı için mürekkep değişikliğinde indeks yalnız geri alma yolunda düşürülür. Arama ekranının yerleşimi ekran görüntüsüyle incelenmedi; doğrulama enstrümantasyon testiyle yapıldı.

### S8 — `:pdf`

`PdfDocumentSource.kt` (SAF + platform `PdfRenderer`), `PdfPageSize.kt`/`PdfPageLayout`, `PdfAnnotationStroke.kt`, `PdfInkMapper.kt`, `PdfExporter.kt`; uygulama tarafında `PdfScreen.kt`/`PdfViewModel.kt`. PDFBox-Android ve metin çıkarma bu adımda kullanılmadı.

Bitti: PDF açılıyor, üzerine el yazısı yazılıyor, dışa aktarılan PDF başka okuyucuda açılıyor — **çekirdek tamamlandı** (2026-12-02).

`:pdf` modülü SAF ile seçilen belgeyi `ParcelFileDescriptor` + `PdfRenderer` ile açar; `PdfDocumentSource` sayfa sayısını ve punto boyutlarını verir, sayfaları tek bir kilit altında beyaz zeminli ARGB bitmap'e çizer (varsayılan 1600 px genişlik). `PdfPageLayout` sayfayı en-boy oranını koruyarak ekrana sığdırır. Açıklamalar `PdfAnnotationStroke` olarak **sayfa puntosunda** tutulur ve **kalıcıdır**: `PdfFingerprint` belgenin SHA-256'sını üretir, `PdfAnnotationRepository` / `pdf_annotation` tablosu (şema v3) kayıtları belge anahtarı + sayfa + z ile saklar; aynı PDF yeniden açılınca `PdfViewModel` bunları geri yükler. Geri alma hem arayüzden hem tablodan siler. `PdfInkMapper` ekran pikseli ↔ punto dönüşümünü yoğunluk (dp) farkını da hesaba katarak yapar, böylece yakınlaştırma/dışa aktarma çözünürlüğü değişse de çizim doğru yerde kalır. Ekranda mevcut `InkSurface` saydam zeminle kullanılır; S Pen/fare girdisi, avuç filtresi ve vektörel stroke üretimi yeniden kullanılır; sayfa başına açıklama listesi ve geri alma vardır. `PdfExporter` bütün sayfaları yeni bir `PdfDocument`'a yazar: sayfa rasteri punto boyutuna ölçeklenir, açıklamalar üstüne **vektörel** çizgi olarak eklenir, `finishPage` sonrası `writeTo` ile SAF çıktısına aktarılır. Kütüphane üst çubuğundaki **PDF** düğmesi ekranı açar; `OpenDocument` ile PDF seçilir, `CreateDocument("application/pdf")` ile dışa aktarılır. Şema v2→v3 göçü (`MIGRATION_2_3`) yalnız `pdf_annotation` tablosunu ve indeksini ekler; mevcut defter, mürekkep, tanıma ve arama verisi korunur. `MigrationTest` gerçek bir v2 veritabanı oluşturup defter/sayfa satırlarını ekliyor, `runMigrationsAndValidate` ile Room şemasını `3.json`a karşı doğruluyor ve göç sonrası hem eski satırları hem de yeni tabloya yazılan açıklamayı okuyor.

Doğrulama: `:pdf` 10 JVM testi (sayfa sığdırma, piksel→punto ve punto→piksel dönüşümü, yoğunluk, gidiş-dönüş, geçersiz kalınlık, SHA-256 parmak izi), `:document` 20 (PDF açıklama deposu ve belirli çizimi geri alma testi), `:recognition` 15, `:search` 19, `:core:model` 14 — toplam **78 birim testi**; `:app` 19 enstrümantasyon testi (yeni: PDF ekranı seçim sunar; 2 sayfalı üretilmiş PDF açılır ve açıklamayla dışa aktarılır; aynı PDF yeni bir ViewModel ile yeniden açılınca açıklama geri yüklenir; geri alınan açıklama yeniden açılınca gelmez), `:core:database` 14 (pdf_annotation CRUD ve v1→v2 + v2→v3 göç testleri) — toplam **33 enstrümantasyon** testi yeşil; `assembleDebug` yeşil.

Sınırlar (dürüstçe): açıklamalar defterle değil **PDF içerik parmak iziyle** ilişkilidir; dosya içeriği değişirse yeni belge sayılır. Açıklamayı tek tek silme arayüzü yoktur (geri alma vardır); belge kayıtlarını temizleme deposu hazırdır ama arayüze bağlanmadı. PDF metni çıkarılmıyor, dışa aktarılan PDF **aranabilir değil** (sayfa rasteri + vektörel mürekkep). Tek/seçili sayfa dışa aktarma yok; bütün sayfalar aktarılır. Yakınlaştırma/kaydırma yok; sayfa ekrana sığdırılır, küçük sayfada yazı alanı küçülür. PDF ekranının yerleşimi ekran görüntüsüyle incelenmedi; doğrulama enstrümantasyon testiyle yapıldı. Not: Enstrümantasyon koşuları arasında uygulama kaldırılmazsa cihazda kalan süreç "No compose hierarchies" hatasına yol açabiliyor; temiz kurulumla koşuldu (2026-12-02).

### S9 — `:backup`

`SmartnoteBackup.kt`, `BackupManifest.kt` + gerçek cihaz testi. Paket bir ZIP'tir: `manifest.json` + `database/smartnote.sqlite` + varsa `files/` altındaki sayfa zeminleri. Veritabanı açık Room bağlantısından `VACUUM INTO` ile tutarlı anlık görüntü olarak alınır (SQLite 3.27 öncesi Android 8/9'da WAL boşaltılıp ana dosya kopyalanır). Manifest; paket/şema sürümü, oluşturma zamanı, SHA-256, bayt boyutu, defter/sayfa/çizim/PDF açıklaması sayımları ve içe aktarılan zemin dosyalarının listesini taşır. Geri yükleme paketi geçici bir SQLite bağlantısıyla açar, şema sürümünü, bütünlüğü, özeti ve sayımları doğrular; sonra canlı veritabanına **tek işlemde** kopyalar. Doğrulama veya kopyalama düşerse mevcut veri korunur. Ayarlar > Yedekleme bölümü SAF ile `.smartnote` yazar ve geri yükler; geri yükleme öncesi onay ister ve başarıda kütüphaneye döner.

Bitti: yedek oluşturuluyor, veri silindikten sonra geri yükleniyor, defter/mürekkep/tanıma/FTS/PDF açıklaması aynı kalıyor — **çekirdek tamamlandı** (2026-12-02).

Doğrulama: `:backup` 5 cihaz testi (uçtan uca yedekle → sil → geri yükle; fazla verinin kaldırılması; zemin dosyasının geri yüklenmesi; bozuk paketin reddi ve mevcut verinin korunması; manifestsiz paketin reddi), `:app` 22 test (ayarlarda yedek düğmeleri) yeşil; `assembleDebug` yeşil.

Sınırlar (dürüstçe): yalnızca manuel yedekleme vardır; zamanlanmış/otomatik paket yedeği ve bulut aktarımı yoktur. İçe aktarılan PDF/görsel zeminleri pakete girer; doğrudan SAF'ta açılan PDF'lerin kendisi pakete girmez, açıklamaları veritabanındadır. Geri yükleme yalnız aynı şema sürümünü kabul eder; daha eski bir yedeği yükseltmek için gelecekte göç hattı gerekir. `VACUUM INTO` desteklemeyen Android 8/9'da yedek anında başka yazma olmaması gerekir. Ayarlar ekranının yerleşimi ekran görüntüsüyle incelenmedi; düğmeler enstrümantasyon testiyle doğrulandı.

### S10 — `:capture`

`QuickNoteActivity.kt`, `QuickNoteWidgetProvider.kt` (RemoteViews), `QuickNoteUseCase.kt` + Inbox; `ACTION_SEND text/plain` filtresi. Sayfaya klavye metni için şema v4 (`page.typed_text`) ve `MIGRATION_3_4` eklendi.

Bitti: hızlı not yazılıyor, başlıklı not kendi defterine, başlıksız not tek **Inbox** defterine sayfa olarak kaydediliyor; metin düzenleyicide görünüyor ve FTS indeksinde `typed` kaynağıyla bulunuyor — **çekirdek tamamlandı** (2026-12-02).

Doğrulama: `:document` 23 JVM testi (hızlı not başlığı, Inbox'ta toplama, boş metin reddi), `:app` 20 enstrümantasyon testi (hızlı not ekranı gerçek veritabanına yazıyor ve aramada bulunuyor; kütüphanede hızlı not düğmesi) yeşil; `assembleDebug` yeşil.

Sınırlar (dürüstçe): paylaşım yalnız `text/plain` kabul eder; PDF/görsel paylaşımı S11'de. Widget Glance yerine RemoteViews kullanır ve yalnız hızlı not ekranını açar. Inbox ayrı bir sınıflandırma/etiketleme ekranı değildir; başlıksız notların toplandığı defterdir. Hızlı notta başlık alanı isteğe bağlıdır; metin düzenleyicide ilk 8 satır gösterilir, tam düzenleme için ayrı bir metin düzenleyici henüz yoktur.

### S11 — Samsung Notes içe aktarma (PDF/görsel)

Sınırlar ve gerekçe: [ADR-0003](ADR/0003-samsung-notes-import.md). `.sdocx` **kapsam dışı**; tersine mühendislik yapılmaz.

`DocumentImporter.kt` (SAF `ACTION_OPEN_DOCUMENT` + `ACTION_SEND` → `PdfDocumentSource` → sayfa başına PNG zemin; PNG/JPG tek sayfa), `ShareImportActivity.kt` (`application/pdf` ve `image/*`), kütüphanede **İçe aktar** akışı; şema v5 `page.background_ref` ve `MIGRATION_4_5`.

Bitti: Samsung Notes'tan PDF/görsel olarak dışa aktarılan belge içe aktarılıyor, her PDF sayfası ayrı sayfa ve kalıcı PNG zemin oluyor, üzerine kalemle yazılıyor; görsel tek sayfa olarak geliyor. Paylaşım menüsünden PDF/görsel alınabiliyor. `DocumentImportTest` gerçek 2 sayfalı PDF ve 200×300 PNG ile zemin dosyalarını ve sayfa boyutlarını doğruluyor.

Doğrulama: `:app` 22 enstrümantasyon testi (2 içe aktarma testi dahil), `:core:database` 16 (v4→v5 göçü), `:backup` 5; `:document` 23, `:search` 19, `:recognition` 15, `:pdf` 10, `:core:model` 14 JVM testi yeşil; `assembleDebug` yeşil.

Sınırlar (dürüstçe): "son içe aktarmayı geri al" yoktur; içe aktarma yeni bir defter oluşturur ve kullanıcı defteri çöpe taşıyabilir. Gömülü PDF metni çıkarılmaz (PDFBox/aranabilir katman yok), bu yüzden içe aktarılan PDF metni aramada çıkmaz. Görsel/PDF zemin dosyaları uygulama `files/imports` altındadır ve `.smartnote` yedeğine dahildir; geri yüklemede dosya yolları yeni cihazın `files/imports` klasörüne eşlenir. Büyük PDF'lerde tüm sayfalar PNG olarak yazılır; bellek/disk ölçümü yapılmadı.

---

## 4. İlk derleme kilometre taşı — M0

**M0 = iskeletin gerçek cihazda açılması.** Hedef tarih değil, koşullar:

1. `./gradlew :app:assembleDebug` → exit 0
2. `./gradlew :app:testDebugUnitTest` → exit 0 (S0'da boş test seti kabul)
3. `./gradlew :app:installDebug` → cihazda açılıyor
4. Uygulama adı, tema ve boş Kütüphane ekranı görünüyor; logcat'te `FATAL EXCEPTION` yok
5. Üretilen APK yolu ve boyutu bu belgenin sonuna "M0 kanıtı" olarak işlenir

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

Senkronizasyon, AI modülü, ileri düzey PDF metin/görsel düzenleme, bilgi grafiği, ses-yazı senkronizasyonu, Microsoft To Do entegrasyonu, katman UI'ı, mühendislik araçları. Hiçbiri için sahte buton veya işlevsiz ekran bırakılmaz. Samsung Notes `.sdocx` çözümü ve raster el yazısının yeniden tanınması da kapsam dışıdır ([ADR-0003](ADR/0003-samsung-notes-import.md)); içe aktarma yalnız PDF/görsel ile yapılır.

---

## M0 kanıtı — 2026-12-02

M0, gerçek **Samsung Galaxy Tab S10 Ultra (SM-X920, Android 16 / API 36)** üzerinde kapatıldı. Emülatör bu makinede kullanılamadı (konuk Android açılışı tamamlanmadı, `adb` cihazı `offline` gösterdi); dört koşul gerçek cihazda doğrulandı.

| Koşul | Sonuç |
| --- | --- |
| `./gradlew :app:assembleDebug` | exit 0 |
| `./gradlew :app:testDebugUnitTest` | exit 0 (S0'da test seti boş) |
| `./gradlew :app:installDebug` | `BUILD SUCCESSFUL`, "Installed on 1 device." |
| Açılış + logcat | `topResumedActivity=com.bulent.smartnote/.MainActivity`, `mCurrentFocus` aynı pencere, `pidof` = 31868 (15 sn sonra da ayakta), crash tamponu ve `FATAL EXCEPTION`/ANR taraması boş |

- APK: `app/build/outputs/apk/debug/app-debug.apk` — 9.277.416 bayt (9,28 MB).
- Cihaz: `SM-X920`, Android 16, API 36; kurulum `adb` 36.0.2 ile.
- Sınır: boş Kütüphane ekranının içeriği ekran görüntüsü/erişilebilirlik ağacıyla ayrıca kontrol edilmedi; kanıt odaklı pencere, ayakta süreç ve temiz logcat'tir.
