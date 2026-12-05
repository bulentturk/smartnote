# SMARTNOTE — Akıllı Dijital Defter

S Pen öncelikli, native Android (Kotlin + Jetpack Compose + Jetpack Ink) not alma, PDF çalışma ve teknik çizim ortamı.

> **Durum: Faz 0 tamamlandı — M0 kapandı (2026-12-02).** Depoda çalışan bir Compose iskeleti var: `:app:assembleDebug` yeşil, APK 9,28 MB. Uygulama Galaxy Tab S10 Ultra (**SM-X920, Android 16 / API 36**) üzerinde kuruldu ve açıldı; süreç ayakta, `MainActivity` odakta, logcat'te çökme/ANR yok (kanıt: [PHASE1-PLAN §4](docs/PHASE1-PLAN.md#m0-kanıtı--2026-12-02)). Emülatör bu makinede konuk açılışını tamamlamadı (`offline`), doğrulama gerçek tablette yapıldı. Faz 1'de **S1–S11 çekirdeği tamamlandı** (`:core:model`, `:core:database`, `:core:ui` + navigasyon, `:document`, `:ink`, `:recognition`, `:search`, `:pdf`, `:backup`, hızlı not, içe aktarma) — 127 birim + 62 enstrümantasyon testi yeşil. Kütüphane gerçek veritabanından besleniyor (defter oluşturma, çöpe taşıma, geri yükleme) ve defter açılıp sayfaya parmak/kalemle çizim yapılabiliyor; çizim vektörel stroke olarak saklanıyor, uygulama yeniden açıldığında geri geliyor, geri alma çalışıyor. Düzenleyicideki **Kalem/Silgi/Seçim** araç seçicisiyle silgiye geçilir; silgi yoluna yaklaşan çizimler silinir, **Geri al** son silmeyi geri getirir ve silme sayfanın tanıma sonucunu aramadan düşürür. **Seçim** aracıyla kement içine alınan çizimler seçilir, sınır kutusundan sürüklenerek taşınır veya tek düğmeyle silinir; taşıma da geri alınabilir. Alt ortadaki düğmelerle sayfa 1:1–6× arasında yakınlaştırılır, iki parmakla da odak noktası sabit kalacak biçimde yakınlaştırılıp kaydırılabilir ve **Kaydır** aracıyla görünüm taşınır; **Kalem** seçiliyken fırça (kalem, kurşun, fosforlu, dolmakalem) ve ince/orta/kalın uç seçilir, seçim sonraki çizimlere renk, kalınlık, saydamlık ve basınç profili olarak yansır, fosforlu kalem basınçtan bağımsız sabit kalınlıkta ve mürekkebin altında çizilir; sayfa katmanı ölçeklendiği için silgi ve kement hesapları sayfa koordinatında kalır, ölçekten etkilenmez. Kütüphane kartındaki **yıldız** ile favoriye alınan defterler listenin başına sıralanır; favori durumu kalıcıdır ve `updated_at` değişmediği için "son kullanılan" sırasını bozmaz. Düzenleyicide **Tanı** düğmesi sayfa mürekkebini ML Kit ile cihazda metne çeviriyor ve sonucu sayfayla birlikte saklıyor; Ayarlar > El yazısı tanıma bölümünden TR/EN modelleri indirilebiliyor (Wi-Fi koşullu, dil başına ~20 MB). Kütüphanedeki **Arama** ekranı tanınan metni FTS4 indeksinde Türkçe normalizasyonla (I/ı, İ/i) arıyor; sonuç ilgili sayfayı açıp eşleşen bölgeyi çerçeveliyor, geri alınan çizim tanıma sonucunu ve arama kaydını düşürüyor. Kütüphanedeki **PDF** düğmesi SAF ile PDF açıyor, sayfayı `PdfRenderer` ile çiziyor, üzerine vektörel el yazısı açıklama alıyor, açıklamaları PDF içerik parmak iziyle Room'da kalıcı saklıyor (aynı PDF yeniden açılınca geri geliyor) ve tüm sayfaları ya da yalnızca görüntülenen sayfayı (**Bu sayfa**) açıklamalarla yeni bir PDF olarak dışa aktarıyor; kaynak PDF baytları açılışta değil dışa aktarma anında okunuyor (açılışı hızlandırması bekleniyor; büyük PDF'lerdeki hız ve bellek kazancı henüz ölçülmedi). Dışa aktarılan PDF, kaynak belgenin metni sayfa sayfa çıkarılıp sayfaların üzerine **görünmez metin katmanı** olarak yazıldığı için başka okuyucularda aranabilir kalır. Kütüphanedeki **Hızlı not** düğmesi ve ana ekran widget'ı klavye metnini Inbox'a veya başlıklı bir deftere kaydediyor; metin düzenleyicide görünüyor ve aramada bulunuyor. Kütüphanedeki **İçe aktar** ve Android paylaşım menüsü PDF/görseli sayfa zemini olarak içe aktarıyor; PDF'in her sayfası ayrı sayfa oluyor ve üzerine kalemle yazılabiliyor. Yeni defterde **9 yerleşik sayfa şablonu** (boş, çizgili, kareli, noktalı, Cornell, mühendislik, izometrik, günlük plan, haftalık plan) seçilebiliyor; düzenleyicideki **Sayfa ekle** ile seçilen şablon mevcut deftere ekleniyor ve **Şablon** düğmesiyle mevcut sayfanın şablonu değiştirilebiliyor. Günlük/haftalık planların tarih, gün ve saat etiketleri elle girilmiyor; plan şablonuna geçiş anında tabletin saatinden alınıp kalıcı saklanıyor ve tabletin saat dilimi ve diline göre otomatik üretiliyor. İçe aktarılmış zeminin şablonu, görsel verisi kaybolmasın diye değiştirilemiyor. Ayarlar > **Yedekleme** bölümü defterleri, mürekkebi, tanıma sonuçlarını ve PDF açıklamalarını `.smartnote` paketine yazıp geri yükleyebiliyor. Otomatik uçtan uca test `FakeRecognizer` ile koşuyor; buna ek olarak SM-X920'de tr-TR modeli Wi-Fi ile indirildi ve sentetik "H" çizimi gerçek ML Kit ile "H" olarak tanındı (2026-12-02) ([PHASE1-PLAN S6](docs/PHASE1-PLAN.md)). Fırça çeşitleri henüz yok. Mürekkep yakalama Compose ile yapılıyor; `androidx.ink` hedefi korunuyor ama henüz kullanılmıyor ([PHASE1-PLAN S5](docs/PHASE1-PLAN.md)).

## Neden

Mevcut not uygulamaları ya yalnızca not alır (Samsung Notes, Goodnotes), ya yalnızca PDF okur (Xodo), ya da yalnızca çizim yapar (Concepts). SMARTNOTE; kişisel bilgi yönetimi, PDF çalışma, mühendislik çizimi, toplantı ve iş takibini tek çalışma ortamında birleştirmeyi hedefler. Fark yaratan nokta **el yazısının raster görüntü değil, düzenlenebilir vektörel stroke verisi olarak saklanması ve bu veriden aranabilir metin üretilmesidir.**

## Hedef platform

| Öncelik | Platform |
| --- | --- |
| 1 | Samsung Galaxy tabletler + S Pen |
| 2 | Diğer Android tabletler |
| 3 | Android telefonlar |
| Ayrıca | Samsung DeX (klavye + fare) |

`minSdk 26` — gerekçe ve doğrulama adımları: [ADR-0001](docs/ADR/0001-ink-api-ve-minsdk.md).

## Teknoloji özeti

Kotlin · Jetpack Compose · Jetpack Ink (`androidx.ink` 1.0.0) · ML Kit Digital Ink Recognition · Room + SQLite FTS · Coroutines/Flow · DataStore · WorkManager · Storage Access Framework · MVVM + modüler mimari.

Ayrıntılı gerekçe ve sürüm doğrulaması: [docs/LIBRARIES.md](docs/LIBRARIES.md).

## Belgeler

| Belge | İçerik |
| --- | --- |
| [PROJECT_SPEC.md](PROJECT_SPEC.md) | Ürün şartnamesi: tasarım, mürekkep motoru, tanıma, PDF, dışa aktarma, teknik araçlar, yenilikçi özellikler, kabul kriterleri |
| [ROADMAP.md](ROADMAP.md) | 4 faz, çıkış kriterleri, riskler |
| [docs/PHASE1-PLAN.md](docs/PHASE1-PLAN.md) | Faz 1 somut plan: modüller, dosya yazma sırası, araç zinciri, ilk derleme kilometre taşı M0 |
| [docs/ADR/0001-ink-api-ve-minsdk.md](docs/ADR/0001-ink-api-ve-minsdk.md) | ADR: Ink API 1.0.0 (1.1 alfa değil), `minSdk 26`, araç zinciri sürümleri |
| [docs/ADR/0003-samsung-notes-import.md](docs/ADR/0003-samsung-notes-import.md) | ADR: Samsung Notes'tan içe aktarma — yalnız PDF/görsel, `.sdocx` desteklenmez |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Modül sınırları, veri akışı, iş parçacığı ve performans modeli |
| [docs/DATA-MODEL.md](docs/DATA-MODEL.md) | Stroke şeması, defter/sayfa/görev varlıkları, FTS indeksi |
| [docs/LIBRARIES.md](docs/LIBRARIES.md) | Kütüphane sürümleri, lisanslar, PDF SDK değerlendirmesi |

## Kurulum

Depo kökü Android projesinin köküdür.

```bash
git clone https://github.com/bulentturk/smartnote.git
cd smartnote
./gradlew :app:assembleDebug      # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug       # bağlı cihaz/emülatöre kurar
```

- JDK 17+ ve Android SDK gerekir. `local.properties` (SDK yolu) commit edilmez.
- Derleme, sistemdeki JDK 25 yerine **JDK 21** (Android Studio JBR) ile çalıştırıldı; Gradle 8.13 JDK 25'i çalıştırmıyor. `sourceCompatibility`/`jvmTarget` 17.
- **Windows uyarısı:** Proje yolu ASCII dışı karakter içeriyorsa (bu makinede "Bülent TÜRK") Gradle 8.13'ün test worker'ı `Could not find or load main class worker.org.gradle…GradleWorkerMain` ile düşer: daemon classpath argfile'ını UTF-8 yazıyor, JVM onu yerel kodlamayla (cp1254) okuyor ([gradle/gradle#30304](https://github.com/gradle/gradle/issues/30304)). Burada testler şöyle koşuluyor:
  ```bash
  ./gradlew -Dorg.gradle.jvmargs="-Xmx2048m -Dfile.encoding=windows-1254" :core:model:test
  ```
  Kalıcı çözüm S0B (Gradle 9.9.3) yükseltmesidir; `gradle.properties` içine makineye özgü kodlama yazılmadı.
- İskelet **AGP 8.13.0 / Gradle 8.13 / Kotlin 2.1.20 / compileSdk 36** ile kilitli (makinede yalnız `platforms;android-36` kurulu). Hedef sürümler AGP 9.5.3 / Gradle 9.9.3 / Kotlin 2.4.21 / compileSdk 37'dir ve yükseltme [docs/PHASE1-PLAN.md](docs/PHASE1-PLAN.md) §3 **S0B** adımıdır.

## Geliştirme kuralları

1. Her modülden sonra derleme ve birim testi çalıştırılır; çalışmayan kod `main` dalına girmez.
2. Uygulanmamış özellik "tamamlandı" olarak işaretlenmez, sahte buton veya işlevsiz ekran bırakılmaz.
3. Gerçek Samsung tablet üzerinde doğrulanamayan S Pen özellikleri (basınç, eğim, hover, palm rejection, uzaktan hareket) "doğrulanmadı" olarak listelenir.
4. Kullanıcı izni olmadan kişisel notlar, ses kayıtları ve teknik dokümanlar harici servislere gönderilmez.
5. Lisansı belirsiz üçüncü taraf SDK'lar entegre edilmez.
6. Dinamik sürüm (`+`, `latest.release`) kullanılmaz; tüm sürümler `gradle/libs.versions.toml` içinde kilitlidir.

## Lisans

Apache License 2.0 — bkz. [LICENSE](LICENSE).
