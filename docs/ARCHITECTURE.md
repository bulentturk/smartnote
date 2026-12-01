# Mimari

Durum: tasarım (Faz 0). Kod henüz yok; bu belge modül sınırlarını ve kuralları bağlayıcı biçimde tanımlar.

## 1. Katmanlar

```
UI (Compose) ──► ViewModel ──► UseCase ──► Domain modülleri
                                              │
                            ┌─────────────────┼──────────────────┐
                            ▼                 ▼                  ▼
                      Ink Engine        Document Engine      PDF Engine
                            │                 │                  │
                            ▼                 ▼                  ▼
                     stroke deposu      Room / FTS         dosya (SAF)
                            │
                            ▼
                    Recognition Engine ──► Search Engine
```

## 2. Modüller

| Modül | Sorumluluk | Bağımlı olduğu |
| --- | --- | --- |
| `core:model` | Ortak veri tipleri, ID'ler, hata tipleri | — |
| `core:database` | Room varlıkları, DAO'lar, migration | `core:model` |
| `core:datastore` | Tercihler, tema, dil, son konum | `core:model` |
| `core:ui` | Tema, tipografi, ortak bileşenler | `core:model` |
| `ink` | Stroke üretimi, ıslak mürekkep render, fırça tanımları, silgi | `core:model` |
| `document` | Defter/klasör/sayfa yönetimi, şablonlar | `core:model`, `core:database` |
| `pdf` | PDF açma, render, açıklama katmanı, dışa aktarma | `core:model`, `ink` |
| `recognition` | ML Kit sarmalayıcı, model indirme, tanıma kuyruğu | `core:model` |
| `search` | FTS indeks yazımı ve sorgu, bölge vurgusu | `core:database` |
| `tasks` | Görev varlıkları, not bağlantısı | `core:model`, `core:database` |
| `capture` | Widget, paylaşım menüsü, hızlı not, tarama | `document`, `ink` |
| `backup` | Yedek/geri yükleme, SAF dışa aktarım | `document`, `pdf` |
| `ai` (Faz 4) | Sağlayıcı bağımsız asistan arayüzü | `search` |
| `app` | Navigasyon, DI, AnaActivity | hepsi |

**Kural:** Bağımlılık yönü yukarıdan aşağıya. `ink` modülü veritabanını, `pdf` modülü UI'ı bilmez. Tanıma ve arama modülleri çizim iş parçacığında çalışmaz.

## 3. Mürekkep veri akışı

1. Stylus/parmak eventi UI iş parçacığında yakalanır; palm filtresi burada uygulanır.
2. Aktif cihaz (kalem/parmak) ayrımı yapılır; iki kaynak aynı anda bağımsız stroke üretir.
3. Islak mürekkep `InProgressStrokes` ile en düşük gecikmeyle çizilir.
4. Stroke bittiğinde `Stroke` nesnesine dönüşür, sayfaya eklenir ve bellekteki sayfa modeline yazılır.
5. Stroke, yerel kayıt kuyruğuna (append-only journal) girer; toplu yazım aralıklı yapılır.
6. Sayfa "kirlendi" olarak işaretlenir; belirli aralıkta (ör. 1–2 sn) tanıma için kuyruğa alınır.
7. Tanıma sonucu gelince metin, ilgili stroke grubu ID'leriyle indekse yazılır.

## 4. İş parçacıkları ve ana iş parçacığı kuralları

| İş | Yer |
| --- | --- |
| Stylus event, ıslak mürekkep render | UI / Render iş parçacığı (ana iş parçacığında ağır iş yapılmaz) |
| Stroke serileştirme, journal yazımı | `Dispatchers.IO` |
| Tanıma (ML Kit) | `Dispatchers.Default`, sınırlı eşzamanlılık (tek kuyruk) |
| PDF render | Ayrı thread havuzu, sayfa önizleme için düşük öncelik |
| FTS yazımı/sorgusu | `Dispatchers.IO` |

**Yasak:** Tanıma, veritabanı veya dosya G/Ç işleminin UI iş parçacığında çalışması.

## 5. Kayıt ve kurtarma

- İki katmanlı kayıt: hızlı append-only stroke journal + periyodik sayfa anlık görüntüsü (snapshot).
- Her stroke yazımı atomiktir; yarım yazılmış stroke kurtarmada atılır.
- Açılışta journal ile son snapshot birleştirilir; çökme testi zorunlu birim testidir.
- Dışa aktarma ve yedekleme işlemleri arka planda WorkManager ile yürür ve yarıda kesilirse yeniden denenebilir.

## 6. Performans bütçeleri (ölçülecek, tahmin değil)

| Ölçüm | Hedef | Ölçüm yöntemi |
| --- | --- | --- |
| Kalem girdi gecikmesi | Hissedilir değil; cihaz başına ölçülür | Gerçek cihazda yavaşlatılmış video / frame time |
| Kare süresi (yazarken) | 16 ms altı | Macrobenchmark / Perfetto |
| Soğuk açılış | Ölçülür ve kaydedilir | Macrobenchmark |
| 300 sayfalık defter açılışı | Kabul edilebilir; ölçüm zorunlu | Elle senaryo + Perfetto |
| 200 sayfalık PDF kaydırma | Takılma yok | Elle senaryo |

Rakamlar ölçülmeden "hızlı" iddiası dokümana yazılmaz.

## 7. Gizlilik ve çevrimdışı

- Varsayılan: hiçbir ağ isteği. Tanıma modelleri kullanıcı seçimiyle indirilir.
- AI modülü isteğe bağlı ve açıkça onay gerektirir; hangi verinin gönderildiği ekranda yazılır.
- Notlar, ses ve dokümanlar kullanıcı izni olmadan harici servise gönderilmez.
- Loglarda not içeriği tutulmaz.
