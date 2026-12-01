# ROADMAP — Geliştirme Yolu Haritası

Son güncelleme: 2026-12-01 · Durum: Faz 0

İşaretler: `[x]` depo içinde yapıldı · `[ ]` yapılmadı. **Hiçbir özellik gerçek cihazda doğrulanmadan tamamlandı sayılmaz.**

---

## Faz 0 — Kuruluş (devam ediyor)

- [x] GitHub deposu, Apache-2.0 lisans, README
- [x] `PROJECT_SPEC.md` (ürün şartnamesi)
- [x] Mimari ve veri modeli belgeleri
- [x] Kütüphane ve lisans değerlendirmesi
- [ ] Geliştirme ortamının incelenmesi (JDK, Android Studio, SDK, Gradle, gerçek cihaz)
- [ ] Android proje iskeleti ve ilk başarılı derleme (`./gradlew assembleDebug`)

**Çıkış kriteri:** Boş bir Compose ekranı gerçek cihazda/emülatörde açılıyor ve derleme hatasız.

> Not: Android projesini oluşturmak, derlemek ve APK üretmek yerel makine erişimi gerektirir. Depo bu adıma hazırdır; iskelet ilk derlemeden önce oluşturulur.

## Faz 1 — Temel akıllı defter

- [ ] Ana ekran ve kütüphane (defter/klasör ızgarası, favoriler, son kullanılanlar)
- [ ] Klasör, defter, sayfa yönetimi (oluştur, yeniden adlandır, sırala, sil, geri dönüşüm kutusu)
- [ ] Ink Engine: stroke yakalama, InProgressStrokes ile düşük gecikmeli ıslak mürekkep, Stroke olarak kuruma
- [ ] Kalemler: tükenmez, kurşun, fosforlu, marker (ilk set) + renk/kalınlık/şeffaflık
- [ ] Silgiler: stroke silme, alan silgisi
- [ ] Seçim: kement ve dikdörtgen; taşıma, ölçekleme, döndürme
- [ ] Geri al / ileri al
- [ ] Otomatik kayıt ve çökme sonrası kurtarma
- [ ] Tanıma: ML Kit `TR_TR` + `EN` modelleri, arka planda çalışma, model indirme yönetimi
- [ ] Arama: FTS indeksi, sonuçta sayfa + bölge vurgusu
- [ ] PDF okuma ve üzerine el yazısı açıklama
- [ ] PDF dışa aktarma (tek/çok sayfa, aranabilir PDF)
- [ ] Kurulabilir APK

**Çıkış kriteri:** Şartnamenin §12 kabul kriterlerinden en az 9'u gerçek cihazda kanıtla karşılanır.

## Faz 2 — Profesyonel çalışma

- [ ] Gelişmiş PDF düzenleme (metin/görsel değiştirme — SDK kararına bağlı)
- [ ] Aranabilir PDF katmanı ve açıklamaların kalıcı/geri alınabilir dışa aktarımı
- [ ] Şablon kütüphanesi (Cornell, teknik, planlama, izometrik, milimetrik)
- [ ] Çoklu sekme ve bölünmüş ekran çalışma modu
- [ ] Akıllı şekiller (elle çizileni geometrik nesneye dönüştürme)
- [ ] Katmanlar ve kilit
- [ ] Mühendislik araçları (cetvel, açıölçer, pergel, ölçülendirme, ızgaraya yapışma)
- [ ] Sembol kütüphaneleri (elektrik, hidrolik, pnömatik) + kullanıcı sembolleri
- [ ] Kaynak bağlantıları (Smart Reference)

## Faz 3 — Akıllı bilgi yönetimi

- [ ] Notlar arası bağlantılar ve bilgi grafiği
- [ ] Ses kaydı ile el yazısı zaman senkronizasyonu (Smart Audio)
- [ ] Görev yönetimi ve Microsoft To Do / Graph API altyapısı
- [ ] Markdown / Obsidian alışverişi
- [ ] Gelişmiş yedekleme ve senkronizasyon
- [ ] Zaman çizelgesi (Smart Timeline)

## Faz 4 — Yapay zekâ destekli çalışma

- [ ] Kişisel bilgi asistanı (isteğe bağlı, kullanıcı onaylı)
- [ ] PDF analiz asistanı
- [ ] Kaynak gösteren semantik arama
- [ ] Teknik öğrenme sistemi (bilgi kartı, aralıklı tekrar)
- [ ] Akıllı sınıflandırma (Inbox)

---

## Gerçek Samsung tablette doğrulanması gerekenler

Emülatörde anlamlı biçimde test edilemeyen, cihaz gerektiren maddeler. Bunlar **doğrulanmadı** durumundadır:

- Kalem basıncı ve eğiminin gerçek S Pen ile ölçülmesi
- Hover / kalem ucu önizlemesi
- Palm rejection davranışı
- S Pen fiziksel tuşu ile geçici silgi
- S Pen uzaktan hareket (air actions) desteği
- DeX modunda klavye/fare kısayolları
- AMOLED tema ve düşük gecikme ölçümleri

## Riskler

| Risk | Etki | Azaltma |
| --- | --- | --- |
| Ink API 1.1 alfa sürümünde API değişikliği | Orta | Kararlı `1.0.0` ile başla; özel fırça programatik tanımı gerekiyorsa 1.1.x'e geçiş planla |
| ML Kit model boyutu (~20 MB/dil) | Düşük | Modeller yalnızca kullanıcı seçince indirilsin; Wi-Fi koşulu |
| PDF motorunun lisans/maliyet sınırı | Yüksek | Faz 1'de açık kaynak (Apache-2.0) yol; ileri düzenleme için SDK kararı ayrı |
| Büyük PDF ve uzun defterlerde bellek | Yüksek | Sayfa bazlı bellek yönetimi, görünür alan dışını boşaltma, ölçüm zorunlu |
| FTS5 gereksinimi (Room varsayılanı FTS4) | Orta | Önce FTS4 ile başla; gerekirse paketli SQLite değerlendir |
| El yazısı tanıma hatası (Türkçe karakterler) | Orta | Kullanıcı düzeltmesi + kişisel sözlük akışı |
