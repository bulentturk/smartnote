# SMARTNOTE — Ürün Şartnamesi

Sürüm: 0.1 (Faz 0) · Durum: şartname · Son güncelleme: 2026-12-01

Bu belge bağlayıcı ürün şartnamesidir. Bir madde ancak gerçek cihazda veya gerçek derlemede doğrulandığında "karşılandı" sayılır.

---

## 1. Tasarım ve kullanıcı deneyimi

- Modern, minimalist, premium görünüm; Material 3 ilkeleri.
- Tablet öncelikli, telefon uyumlu düzen.
- Temalar: açık, koyu, AMOLED siyah, kağıt tonu.
- Türkçe ve İngilizce arayüz (uygulama içi dil değiştirme).
- Yatay/dikey ekran; sağ ve sol el kullanımına uygun yerleşim.
- Özelleştirilebilir araç çubukları; sabit ve hareketli kalem çubuğu.
- Tam ekran odaklanma modu.
- Sekmeler: birden fazla notu aynı anda açma, bölünmüş ekran çalışma modu.
- Kaldığı sayfayı ve yakınlaştırma seviyesini hatırlama.
- Klavye ve fare kısayolları; Samsung DeX uyumluluğu.

**Kabul:** Tablet ve telefonda düzen bozulmuyor; tema değişimi yeniden başlatma gerektirmiyor; dil değişimi tüm ekranlara yansıyor.

## 2. Gelişmiş S Pen ve el yazısı motoru

Uygulamanın en kritik modülü. Hedef: kağıda yazmaya yakın, düşük gecikmeli deneyim.

### 2.1 Girdi

- Kalem basıncı algılama.
- Kalem eğimi ve yön algılama.
- Hover ve kalem ucu önizleme.
- Palm rejection (avuç içi reddi).
- S Pen fiziksel tuşu: basılı tutarak geçici silgi.
- Donanım destekliyorsa S Pen uzaktan hareket (air actions).
- "Sadece kalemle yazma" ve "parmakla yazma/çizme" modları.
- Parmakla kaydırma ve yakınlaştırma.
- Hareket tahmini (input prediction) ve akıcı çizgi.
- Ayarlanabilir çizgi yumuşatma.
- Kalem basınç hassasiyeti profilleri.
- Kalem ve parmak girdilerinin bağımsız yönetimi.

### 2.2 Kalem türleri

Tükenmez, dolma, jel, kurşun, teknik çizim kalemi, fırça, marker, fosforlu, kaligrafi, lazer işaretleyici ve kullanıcı tanımlı kalemler. Her kalem için renk, kalınlık, şeffaflık, basınç eğrisi ve (uygunsa) uç açısı. Favori kalemler tek dokunuşla erişilebilir.

### 2.3 Silgi ve seçim

- Çizgiyi tamamen silme (stroke silme).
- Kısmi silme (piksel/segment bazlı).
- Alan silgisi.
- Yalnızca fosforlu kalem izlerini silme.
- Kement (lasso) ve dikdörtgen seçim.
- Seçimi kopyalama, taşıma, döndürme, ölçekleme.
- Yazılmış notun rengini ve kalınlığını sonradan değiştirme.
- Geri al / ileri al geçmişi.
- Sayfalar ve defterler arasında içerik taşıma.
- Katmanlar ve nesne kilitleme.

### 2.4 Depolama kuralı

El yazısı **raster görüntü olarak değil**, düzenlenebilir vektörel stroke verisi olarak saklanır. Her stroke: koordinat, basınç, eğim, zaman damgası, kalem türü, renk, kalınlık ve sayfa referansı taşır (bkz. [docs/DATA-MODEL.md](docs/DATA-MODEL.md)).

**Kabul:** Avuç içi teması çizgi oluşturmaz; kalemle yazarken gecikme hissedilir değildir; yazılmış bir çizginin rengi sonradan değiştirilebilir ve geri alınabilir.

## 3. El yazısı tanıma ve akıllı arama

İlk kullanılabilir sürümün zorunlu parçası. Planlanan motor: ML Kit Digital Ink Recognition (Türkçe modeli mevcut: `TR_TR`, model başına ~20 MB, çevrimdışı çalışır). Alternatif motorlar değerlendirmeye açıktır.

- Kullanıcı yazarken arka planda tanıma; orijinal görüntü değişmez.
- Tanınan metin ayrı arama indeksinde saklanır.
- Defterler ve sayfalar arasında global arama.
- Klavye metni, el yazısı, PDF metni, etiketler ve açıklamalar birlikte aranır.
- Sonuçta doğru sayfa açılır, eşleşen bölge vurgulanır.
- Türkçe karakterler (ı/İ, ş, ğ, ç, ö, ü) ve büyük-küçük harf farkı doğru yönetilir.
- Yazım hatasına toleranslı arama.
- Kullanıcı tanıma hatasını düzeltebilir; indeks güncellenir.
- Mühendislik terimleri için kişisel sözlük.
- Düzenlenen veya silinen el yazısı indeksten düşer.
- Modeller indirildikten sonra çevrimdışı çalışır.

### 3.1 Ek yetenekler

El yazısını düzenlenebilir metne dönüştürme; el yazısını hizalama; orijinali koruyarak temiz görünüm; el yazısıyla yazılan matematiksel ifade tanıma; karalama hareketiyle silme; daire içine alarak seçim; el yazısıyla yazılan kutuları kontrol listesine dönüştürme.

Matematik ve karmaşık diyagram tanıma ayrı modül olarak değerlendirilir; temel el yazısı API'sinin bunları otomatik sağladığı varsayılmaz.

**Kabul:** Türkçe el yazısıyla yazılmış bir kelime global aramada bulunur; sonuç doğru sayfayı ve bölgeyi açar; silinen yazı aramada çıkmaz.

## 4. Dijital defter sistemi

- Sınırsız defter ve klasör, alt klasörler.
- Defter kapakları, favoriler, son kullanılanlar.
- Etiketler, sayfa işaretleri, içindekiler tablosu, sayfa numaraları.
- Sayfaları yeniden sıralama, kopyalama, taşıma, silme.
- Arşiv ve geri dönüşüm kutusu.
- Şifreli / biyometrik erişimli özel defterler.
- Not sürüm geçmişi.
- Notlar ve sayfalar arası bağlantı.
- Otomatik kayıt ve çökme sonrası veri kurtarma.
- Bir defter içinde farklı boyut ve şablonlarda sayfalar.
- İki defter modeli: sayfalı defter (dikey sürekli kaydırma) ve sonsuz tuval.

**Kabul:** Uygulama beklenmedik şekilde kapandığında kaydedilmiş not kaybolmaz.

## 5. Sayfa şablonları

Boş, çizgili, kareli, noktalı, milimetrik, izometrik, Cornell, toplantı notu, günlük/haftalık/aylık planlama, proje yönetimi, teknik öğrenme, teknik hesaplama, problem çözme, kök neden analizi, karar kayıt formu, alışkanlık takibi.

Sayfa ölçüleri: A3, A4, A5, Letter ve özel ölçü. Kullanıcı PDF veya görsel dosyasını şablona dönüştürebilir.

## 6. PDF çalışma merkezi

Uygulama bağımsız bir PDF okuyucu olarak da kullanılabilir.

### 6.1 Okuma

Çok sayfalı ve büyük PDF'lerde akıcılık; içindekiler; küçük sayfa önizlemeleri; metin arama; sayfa numarasına gitme; yer imi; gece modu; metin seçme/kopyalama; taranmış PDF'lerde OCR (uygun motorla).

### 6.2 Açıklama ve düzenleme (üzerine yazma)

El yazısı not, fosforlu vurgulama, altını çizme/üzerini çizme, metin kutuları, yorum ve yapışkan not, ok/şekil/damga, görsel ekleme, el yazısı imza, PDF form alanlarını doldurma, eklenen açıklamaları sonradan düzenleme.

### 6.3 Sayfa yönetimi

Sayfa ekleme/silme, yeniden sıralama, döndürme, kırpma, PDF birleştirme, PDF bölme, seçili sayfaları dışa aktarma, aralara boş not sayfası ekleme, sayfa yanına/çevresine not alanı açma.

### 6.4 İleri düzey düzenleme

Mevcut PDF metnini ve görsellerini doğrudan değiştirmek için ticari veya açık kaynak PDF SDK'ları değerlendirilir. Bu özellik "PDF üzerine yazı ekleme" ile karıştırılmaz; kullanılacak SDK'nın lisansı, maliyeti ve Android uyumu [docs/LIBRARIES.md](docs/LIBRARIES.md) içinde raporlanır. Desteklenmeyen özellik çalışıyormuş gibi sunulmaz. Orijinal PDF korunur; düzenlemeler geri alınabilir biçimde saklanır.

## 7. Dışa aktarma ve yedekleme

Biçimler: PDF, aranabilir PDF, PNG, JPEG, SVG (uygun çizimler), Markdown, TXT, uygulamanın yerel düzenlenebilir formatı.

PDF dışa aktarma: tek sayfa, seçili sayfalar, bütün defter, birden fazla defter, arka planlı/arka plansız, yüksek kaliteli vektörel çıktı, el yazısı görünümü korunurken tanınan metnin aranabilir PDF katmanına eklenmesi, açıklamaları düzenlenebilir tutan dışa aktarma ve açıklamaları sayfaya kalıcı birleştirme seçeneği.

Yedekleme: otomatik ve manuel yedekleme, geri yükleme, cihaz değiştirme. Storage Access Framework ile yerel klasörlere ve desteklenen bulut sağlayıcılarına aktarım.

**Kabul:** Dışa aktarılan PDF farklı okuyucularda açılır; yedeklenen defter tekrar yüklenip düzenlenebilir.

## 8. Mühendislik ve teknik çizim araçları

Cetvel, açıölçer, pergel, geometrik şekiller, ölçülendirme çizgileri, bağlantı noktalarına otomatik hizalama, ızgaraya yapışma, elektrik/hidrolik/pnömatik devre sembolleri, akış ve blok diyagramları, zihin haritaları, matematiksel formüller, düzenlenebilir tablolar, birim dönüştürme, basit hesap makinesi, katmanlı vektörel çizim.

Kullanıcı kendi sembol kütüphanesini oluşturabilir. Elle çizilen şekiller istek üzerine düzgün geometrik nesnelere dönüştürülebilir.

## 9. Yenilikçi özellikler

- **Smart Ink:** El yazısındaki tarih, görev, başlık, bağlantı ve önemli ifadeleri tespit edip uygun aksiyon önerir; yazıyı değiştirmez.
- **Smart Capture:** Ana ekran widget'ı, hızlı not penceresi, Android paylaşım menüsü, web bağlantısı, görsel/ekran görüntüsü, kamerayla fiziksel sayfa tarama, sesli not, belge tarama + perspektif düzeltme. Sınıflandırılmamış her not Inbox'a düşer.
- **Smart Workspace:** Aynı çalışma alanında PDF, el yazısı defteri, teknik çizim ve görev listesi; kapanınca açık dosyalar, sayfa konumları ve panel düzeni geri gelir.
- **Smart Reference:** PDF metni/görseli nota eklendiğinde kaynak dosya ve sayfa numarası otomatik kaydedilir; bağlantıya dokununca orijinalin ilgili sayfası açılır. Web kaynaklarında adres ve erişim tarihi saklanır.
- **Smart Link:** İlişkili notları önerir, çift yönlü bağlantı kurar, kişisel bilgi ağını görselleştirir (ör. rulman notu → yataklama, yağlama, rulman tipleri notları).
- **Smart Timeline:** Proje/konu bazında zaman çizelgesi: toplantı notları, kararlar, hesaplamalar, eklenen belgeler, tamamlanan işler, değişiklik geçmişi.
- **Smart Audio:** Ses kaydı ile stroke zamanlarını eşleştirir; not satırına dokununca ilgili ses anına gider. İsteğe bağlı transkripsiyon ve toplantı özeti.
- **Smart Learning:** Teknik notlardan çalışma soruları, bilgi kartları, aralıklı tekrar, konu takibi, kavram ilişkileri, notlardan sınav, yanlış cevaplanan konuların tekrarı.
- **Smart Task:** Seçili el yazısını/metni göreve dönüştürür: yapılacak, bekleyen, delege, araştırılacak, fikir, termin, öncelik, proje. Görevler kaynak not ve sayfayla bağlantılıdır; Microsoft To Do / Graph API entegrasyonu için altyapı hazırlanır.
- **Smart AI:** İsteğe bağlı modül: not özetleme, uzun PDF analizi, dokümanlara soru sorma, toplantıdan aksiyon çıkarma, benzer not bulma, teknik kavram açıklama, notlardan rapor, doğal dilde kişisel arama. Cevaplarda mümkün olduğunda defter/sayfa/PDF referansı gösterilir. **Yapay zekâ, kullanıcı onayı olmadan orijinal notu asla değiştirmez.**

## 10. Teknik mimari

Yığın: native Android, Kotlin, Jetpack Compose, Jetpack Ink API, ML Kit Digital Ink Recognition, Room + SQLite FTS, Coroutines/Flow, DataStore, WorkManager, Storage Access Framework, MVVM + modüler mimari.

Sürüm numaraları resmî dokümantasyondan doğrulanır ([docs/LIBRARIES.md](docs/LIBRARIES.md)).

Bağımsız modüller: Ink Engine, Document Engine, PDF Engine, Recognition Engine, Search Engine, Notebook Management, Task Management, Knowledge Graph, Audio Engine, AI Engine, Backup and Sync, Import and Export.

Kurallar:

- Çizim, veritabanı, tanıma ve PDF işleri birbirinden ayrılır; ağır işler çizim akıcılığını engellemez.
- Offline-first: temel not alma hesap açmadan ve internet olmadan çalışır.
- Kullanıcı izni olmadan kişisel notlar, ses kayıtları ve teknik dokümanlar harici servislere gönderilmez.
- Tek bir dev dosya yerine test edilebilir modüller; her modül ayrı birim testiyle gelir.

## 11. Geliştirme yolu

Faz 1 (temel): ana ekran/kütüphane, klasör-defter-sayfa yönetimi, S Pen çizim motoru, kalem/silgi/seçim, otomatik kayıt, Türkçe+İngilizce tanıma, global arama, PDF okuma+açıklama, PDF dışa aktarma, kurulabilir APK.

Faz 2 (profesyonel): gelişmiş PDF düzenleme, aranabilir PDF, şablon kütüphanesi, çift ekran ve çoklu sekme, akıllı şekiller, katmanlar, mühendislik araçları, kaynak bağlantıları.

Faz 3 (bilgi yönetimi): not bağlantıları, bilgi grafiği, ses-yazı senkronizasyonu, görev yönetimi, Microsoft To Do, Obsidian/Markdown alışverişi, gelişmiş yedekleme.

Faz 4 (yapay zekâ): kişisel asistan, PDF analiz asistanı, teknik öğrenme, akıllı sınıflandırma, kaynak gösteren semantik arama, kişisel tekrar önerileri.

Ayrıntı: [ROADMAP.md](ROADMAP.md).

## 12. Kabul kriterleri

- [ ] Kalemle yazarken avuç içi teması istenmeyen çizgi oluşturmaz.
- [ ] Türkçe el yazısı global aramada bulunur.
- [ ] Arama sonucu doğru sayfayı ve doğru bölgeyi açar.
- [ ] Beklenmedik kapanmada kaydedilmiş notlar kaybolmaz.
- [ ] Silinen/değiştirilen el yazısı arama sonuçlarına yansımaz.
- [ ] PDF içe aktarılabilir ve üzerine el yazısıyla çalışılabilir.
- [ ] PDF dışa aktarılan notlar farklı PDF okuyucularda açılır.
- [ ] Yedeklenen defter tekrar yüklenip düzenlenebilir.
- [ ] Temel özellikler çevrimdışı çalışır.
- [ ] Büyük defter ve çok sayfalı PDF'lerde performans ölçülür.

Gerçek Samsung tablet üzerinde test gerektiren özellikler ROADMAP'te "doğrulanmadı" olarak listelenir. Ürün vizyonu korunur: **yazma deneyimi her zaman özellik sayısından önemlidir.**
