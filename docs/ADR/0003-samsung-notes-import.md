# ADR-0003 — Samsung Notes'tan içe aktarma

- Durum: **Kabul edildi**
- Tarih: 2026-12-01
- Karar veren: mimari
- İlgili: [../PHASE1-PLAN.md](../PHASE1-PLAN.md) §3 S11
- Numara notu: `ADR-0002` numarası Ink 1.1 geçişi için ayrılmıştır ([ADR-0001](0001-ink-api-ve-minsdk.md)).

## Bağlam

Hedef kullanıcı kitlesinin notlarının önemli bölümü Samsung Notes'ta duruyor. Uygulamaya geçiş, mevcut notların kaybolmamasına bağlı. Samsung Notes üç dışa aktarma yolu sunuyor:

| Yol | Ne verir | Sınır |
| --- | --- | --- |
| Paylaş / `Save as file` → PDF | Görsel düzeni korunan sayfalar | El yazısı **raster**; vektör stroke gelmez |
| Paylaş → Word / PowerPoint | Metin + görseller | El yazısı gömülü görüntü olarak gelir |
| Paylaş → Görsel (PNG/JPG) | Sayfa görüntüsü | Sayfa kimliği, sırası ve katman bilgisi yok |

Yerel `.sdocx` dosyası ZIP tabanlı tescilli bir pakettir (`note.note`, `*.page`, `media/`). Samsung'un yayımlanmış bir okuma SDK'sı yoktur; biçim belgelenmemiştir ve sürümle değişir. Topluluk araçları (Dietrich, sdocx2pdf, Obsidian Importer) tersine mühendislikle sınırlı bir alt küme okuyabiliyor; resmî destek ve ileriye dönük uyumluluk garantisi yok.

Ürün kuralı: desteklenmeyen biçim çalışıyormuş gibi sunulmaz ve sessiz veri kaybı yaratılmaz.

## Karar

1. **Faz 1'de içe aktarma yalnız PDF ve görsel üzerinden yapılır.** Kaynaklar: SAF `ACTION_OPEN_DOCUMENT` (`application/pdf`, `image/*`) ve paylaşım menüsü (`ACTION_SEND`, aynı MIME'lar).
2. **`.sdocx` okunmaz.** Tersine mühendislik yapılmaz, gömülü üçüncü taraf çözücü eklenmez. İçe aktarma ekranında tek cümlelik sınır bildirimi gösterilir: "Samsung Notes dosyaları önce PDF veya görsel olarak dışa aktarılmalıdır."
3. **El yazısı vektör olarak gelmez; bu kabul edilen bir kayıptır.** İçe aktarılan sayfa, raster zemin katmanı + üzerine yazılabilen mürekkep katmanı olarak modellenir. Kullanıcı eski notun üzerine yazmaya devam eder; ancak eski el yazısını düzenleyemez, silemez veya yeniden tanıyamaz.
4. **Metin araması fırsatçıdır.** PDF'te gömülü metin varsa `PdfBox-Android` ile çıkarılıp FTS'e yazılır; raster el yazısı için tanıma **vaat edilmez**. Samsung'un PDF çıktısı raster olduğu için metin katmanı çoğu zaman boş çıkar; bu durum içe aktarma sonrası "aranabilir metin bulunamadı" olarak dürüstçe raporlanır.
5. **İçe aktarma yerel kalır.** Dosya uygulama deposuna kopyalanır; kaynak URI'sine kalıcı bağımlılık kurulmaz (izin kaybolsa da not açılır). Hiçbir veri cihazdan çıkmaz.
6. **İçe aktarma geri alınabilir.** Tek işlem tek `ImportBatch` kimliğiyle işaretlenir; "son içe aktarmayı geri al" yalnız o partide oluşan defter/sayfaları siler.

## Değerlendirilen alternatifler

| Alternatif | Neden kabul edilmedi |
| --- | --- |
| `.sdocx` çözücü yazmak | Belgelenmemiş biçim; her Samsung güncellemesinde kırılır, test edilemez, veri kaybı riski yüksek |
| Topluluk çözücüsünü gömmek | Lisans ve bakım belirsiz; hata ayıklanamayan üçüncü taraf kod çekirdek veri yoluna girer |
| Yalnız Word/PowerPoint içe aktarma | El yazısı yine görüntü olarak gelir; ek bağımlılık getirir, PDF'e göre avantajı yok |
| Hiç içe aktarma sunmamak | Geçiş maliyeti tümüyle kullanıcıya kalır; PDF yolu düşük maliyetle gerçek değer üretir |
| Bulut / ekran görüntüsü otomasyonu | Harici servise veri gönderme riski; offline-first kuralıyla çelişir |

## Sonuçlar

**Olumlu**

- Düşük maliyet, yüksek değer: PDF/görsel yolu platform API'leriyle (SAF, `PdfRenderer`, `PdfBox-Android`) karşılanır.
- Sınırlar kullanıcıya açıkça söylenir; "el yazım kayboldu" sürprizi olmaz.
- Vektör veri yolu ileride açık kalır: belgelenmiş bir dışa aktarma çıkarsa yeni ADR ile değerlendirilir.

**Olumsuz / kabul edilen maliyet**

- Samsung Notes'taki el yazısı düzenlenebilirliği, tanıma ve arama yetenekleri içe aktarılan notta **yoktur**.
- Raster sayfalar büyüktür: 300 DPI A4 bir sayfa onlarca MB tutabilir. Çözünürlük ve sıkıştırma kullanıcıya sorulmaz; bellek dostu varsayılan uygulanır ve dosya boyutu raporlanır.
- Açıklama katmanı raster zeminle hizalanır; yakınlaştırmada zemin pikselleşir (vektör değil).

## Doğrulama adımları (S11)

1. Samsung Notes'ta bir not → `Save as file` → PDF; dosya SAF ile içe aktarılır, sayfa sayısı eşleşir.
2. Aynı not → paylaşım menüsünden SMARTNOTE'a gönderilir; `ACTION_SEND` alıcısı dosyayı içe aktarır.
3. İçe aktarılan sayfaya kalemle yazılır; uygulama kapanıp açıldığında mürekkep durur.
4. Dışa aktarılan PDF başka bir okuyucuda (masaüstü) açılır; zemin + mürekkep görünür.
5. Gömülü metin yoksa arama sonucu üretilmez ve arayüz bunu "metin bulunamadı" olarak söyler — sahte sonuç yok.
6. "Son içe aktarmayı geri al" yalnız o partiyi siler, diğer notlara dokunmaz.

## Yeniden değerlendirme tetikleri

- Samsung belgelenmiş bir `.sdocx` okuma yolu veya SDK yayımlarsa.
- Samsung PDF dışa aktarımı metin katmanı içermeye başlarsa (4. madde yeniden yazılır).
- Kullanıcı geri bildirimi, içe aktarılan notlarda el yazısı düzenleme beklentisini zorunlu kılarsa.
