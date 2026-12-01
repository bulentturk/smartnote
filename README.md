# SMARTNOTE — Akıllı Dijital Defter

S Pen öncelikli, native Android (Kotlin + Jetpack Compose + Jetpack Ink) not alma, PDF çalışma ve teknik çizim ortamı.

> **Durum: Faz 0 — şartname ve mimari.** Bu depoda henüz çalışan uygulama kodu yok. İçerik; geliştirmenin temelini oluşturan şartname, mimari, veri modeli ve kütüphane değerlendirmesidir. Hiçbir özellik "tamamlandı" olarak işaretlenmemiştir.

## Neden

Mevcut not uygulamaları ya yalnızca not alır (Samsung Notes, Goodnotes), ya yalnızca PDF okur (Xodo), ya da yalnızca çizim yapar (Concepts). SMARTNOTE; kişisel bilgi yönetimi, PDF çalışma, mühendislik çizimi, toplantı ve iş takibini tek çalışma ortamında birleştirmeyi hedefler. Fark yaratan nokta **el yazısının raster görüntü değil, düzenlenebilir vektörel stroke verisi olarak saklanması ve bu veriden aranabilir metin üretilmesidir.**

## Hedef platform

| Öncelik | Platform |
| --- | --- |
| 1 | Samsung Galaxy tabletler + S Pen |
| 2 | Diğer Android tabletler |
| 3 | Android telefonlar |
| Ayrıca | Samsung DeX (klavye + fare) |

Minimum API seviyesi, seçilen mürekkep kütüphanesinin gereksinimine göre belirlenir (bkz. [docs/LIBRARIES.md](docs/LIBRARIES.md)); geçici hedef `minSdk 26`.

## Teknoloji özeti

Kotlin · Jetpack Compose · Jetpack Ink (`androidx.ink`) · ML Kit Digital Ink Recognition · Room + SQLite FTS · Coroutines/Flow · DataStore · WorkManager · Storage Access Framework · MVVM + modüler mimari.

Ayrıntılı gerekçe ve sürüm doğrulaması: [docs/LIBRARIES.md](docs/LIBRARIES.md).

## Belgeler

| Belge | İçerik |
| --- | --- |
| [PROJECT_SPEC.md](PROJECT_SPEC.md) | Ürün şartnamesi: tasarım, mürekkep motoru, tanıma, PDF, dışa aktarma, teknik araçlar, yenilikçi özellikler, kabul kriterleri |
| [ROADMAP.md](ROADMAP.md) | 4 faz, çıkış kriterleri, riskler |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Modül sınırları, veri akışı, iş parçacığı ve performans modeli |
| [docs/DATA-MODEL.md](docs/DATA-MODEL.md) | Stroke şeması, defter/sayfa/görev varlıkları, FTS indeksi |
| [docs/LIBRARIES.md](docs/LIBRARIES.md) | Kütüphane sürümleri, lisanslar, PDF SDK değerlendirmesi |

## Kurulum (henüz uygulanabilir değil)

Android projesi henüz iskeletlenmedi. İskelet eklendiğinde:

```bash
git clone https://github.com/bulentturk/smartnote.git
# Android Studio ile açılır; JDK 17+ ve Android SDK gerekir
```

Proje iskeleti oluşturulduğunda bu bölüm gerçek derleme komutlarıyla güncellenecektir.

## Geliştirme kuralları

1. Her modülden sonra derleme ve birim testi çalıştırılır; çalışmayan kod `main` dalına girmez.
2. Uygulanmamış özellik "tamamlandı" olarak işaretlenmez, sahte buton veya işlevsiz ekran bırakılmaz.
3. Gerçek Samsung tablet üzerinde doğrulanamayan S Pen özellikleri (basınç, eğim, hover, palm rejection, uzaktan hareket) "doğrulanmadı" olarak listelenir.
4. Kullanıcı izni olmadan kişisel notlar, ses kayıtları ve teknik dokümanlar harici servislere gönderilmez.
5. Lisansı belirsiz üçüncü taraf SDK'lar entegre edilmez.

## Lisans

Apache License 2.0 — bkz. [LICENSE](LICENSE).
