# Veri Modeli

Durum: tasarım (Faz 0) — şema v6 olarak uygulandı; FTS4 indeksi ve Türkçe normalizasyon S7'de çalışıyor. Aşağıdaki SQL taslak amaçlıdır; tek doğru kaynak Room şemasıdır.

## 1. Kavramlar

`Notebook` → `Page` → `Layer` → `Stroke` → stroke noktaları. Tanıma sonucu `RecognitionResult` stroke grubunu işaret eder. Arama indeksi (`FTS`) metni sayfa ve bölgeye bağlar.

## 2. Temel tablolar (taslak)

```sql
CREATE TABLE notebook (
  id            TEXT PRIMARY KEY,
  title         TEXT NOT NULL,
  cover_ref     TEXT,
  folder_id     TEXT,
  kind          TEXT NOT NULL,          -- 'paged' | 'infinite'
  is_encrypted  INTEGER NOT NULL DEFAULT 0,
  is_favorite   INTEGER NOT NULL DEFAULT 0,
  created_at    INTEGER NOT NULL,
  updated_at    INTEGER NOT NULL,
  deleted_at    INTEGER,                -- geri dönüşüm kutusu
  archived_at   INTEGER
);

CREATE TABLE page (
  id            TEXT PRIMARY KEY,
  notebook_id   TEXT NOT NULL REFERENCES notebook(id) ON DELETE CASCADE,
  position      INTEGER NOT NULL,
  template_id   TEXT NOT NULL,
  width_px      INTEGER NOT NULL,
  height_px     INTEGER NOT NULL,
  camera_json   TEXT,                   -- yakınlaştırma/kaydırma konumu
  version       INTEGER NOT NULL DEFAULT 0,
  created_at    INTEGER NOT NULL,
  updated_at    INTEGER NOT NULL,
  typed_text    TEXT,                   -- hızlı not/paylaşılan klavye metni (v4)
  background_ref TEXT,                  -- içe aktarılan PDF/görsel zemini, uygulama dosyası (v5)
  planner_date  INTEGER                 -- günlük/haftalık plana geçiş anı, tablet saatinden (v6)
);
CREATE INDEX idx_page_notebook ON page(notebook_id, position);
-- Günlük/haftalık plan tarih, gün ve saat etiketleri `planner_date` değerinden türetilir.
-- Plan şablonuna geçildiği anda tabletin saatiyle bir kez alınır ve kalıcı saklanır; plan dışına
-- çıkılınca temizlenir. Plan şablonuyla oluşturulan eski sayfalarda göç, `planner_date` alanını
-- `created_at` ile doldurur; böylece önceki tarih görünümü korunur.

CREATE TABLE layer (
  id          TEXT PRIMARY KEY,
  page_id     TEXT NOT NULL REFERENCES page(id) ON DELETE CASCADE,
  z           INTEGER NOT NULL,
  is_locked   INTEGER NOT NULL DEFAULT 0,
  opacity     REAL NOT NULL DEFAULT 1.0
);

CREATE TABLE stroke (
  id          TEXT PRIMARY KEY,
  page_id     TEXT NOT NULL REFERENCES page(id) ON DELETE CASCADE,
  layer_id    TEXT NOT NULL REFERENCES layer(id) ON DELETE CASCADE,
  tool        TEXT NOT NULL,            -- 'ballpoint' | 'pencil' | 'highlighter' | ...
  color_argb  INTEGER NOT NULL,
  width       REAL NOT NULL,
  opacity     REAL NOT NULL DEFAULT 1.0,
  pressure_curve TEXT,                  -- profil adı
  points      BLOB NOT NULL,            -- sıkıştırılmış nokta dizisi
  point_count INTEGER NOT NULL,
  bbox        BLOB,                     -- x0,y0,x1,y1 (float)
  z           INTEGER NOT NULL,
  deleted_at  INTEGER,
  created_at  INTEGER NOT NULL
);
CREATE INDEX idx_stroke_page ON stroke(page_id, layer_id, z);
```

### 2.1 Nokta kodlaması (tasarım kararı)

`points` içinde her nokta: `x` (Float), `y` (Float), `pressure` (UInt8/UInt16), `tilt` (iki açı, Int8), `t` (göreli zaman, UInt16 ms). Sabit kayıt boyutu → hızlı toplu okuma. Tam stroke sıkıştırılmış olarak saklanır; yazarken bellek modeli ayrı, veritabanına yazım kuyrukla yapılır.

Not: Android Ink API'nin kendi stroke serileştirme biçimi kullanılıyorsa (`ink-storage`), `points` yerine kütüphanenin delta/seri biçimi saklanır; alan adı aynı kalır, içerik biçimi sürüme bağlanır. Bu karar kütüphane doğrulandıktan sonra kesinleşir.

## 3. Tanıma

```sql
CREATE TABLE recognition_result (
  id              TEXT PRIMARY KEY,
  page_id         TEXT NOT NULL REFERENCES page(id) ON DELETE CASCADE,
  stroke_ids      TEXT NOT NULL,        -- virgülle ayrılmış stroke ID'leri
  text            TEXT NOT NULL,
  language_tag    TEXT NOT NULL,        -- 'tr' | 'en'
  confidence      REAL,
  is_user_edited  INTEGER NOT NULL DEFAULT 0,
  bbox            BLOB,
  recognizer_ver  TEXT NOT NULL,
  created_at      INTEGER NOT NULL,
  updated_at      INTEGER NOT NULL
);
CREATE INDEX idx_reco_page ON recognition_result(page_id);
```

Stroke düzenlenir veya silinirse ilgili `recognition_result` geçersiz sayılır, indeksten kaldırılır ve yeniden kuyruğa alınır. Kullanıcı düzeltmesi (`is_user_edited=1`) otomatik tanımayla ezilmez.

## 4. Arama indeksi

Aranacak kaynaklar: tanınan el yazısı, klavye metni, PDF metni (OCR/katman), etiketler, açıklamalar.

```sql
CREATE VIRTUAL TABLE search_fts USING fts4(
  body, tokenize=unicode61,
  content=''
);
CREATE TABLE search_doc (
  id         TEXT PRIMARY KEY,
  page_id    TEXT NOT NULL,
  source     TEXT NOT NULL,   -- 'ink' | 'typed' | 'pdf' | 'tag' | 'note'
  block_id   TEXT,
  bbox       BLOB,
  fts_rowid  INTEGER
);
```

- Room, FTS3/FTS4'ü yerleşik olarak destekler; FTS5 için paketlenmiş SQLite gerekir (bkz. LIBRARIES.md). Faz 1'de FTS4 ile başlanır.
- Türkçe için `unicode61` tokenizer + küçük/büyük harf eşlemesi özel olarak ele alınır (I/ı, İ/i).
- Yazım hatası toleransı: sorgu tarafında önek/toleranslı eşleme; indeks tarafında büyütme yok.
- Silme/güncelleme aynı işlemde `search_fts` ve `search_doc` üzerinde yapılır.

### 4.1 PDF açıklamaları (şema v3, uygulandı)

PDF sayfasına yazılan vektörel açıklamalar içerik parmak iziyle saklanır; böylece dosya farklı bir SAF URI'siyle seçilse de aynı PDF tanınır.

```sql
CREATE TABLE pdf_annotation (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  document_key  TEXT NOT NULL,   -- PDF içeriğinin SHA-256'sı
  page_index    INTEGER NOT NULL,
  z             INTEGER NOT NULL,
  color_argb    INTEGER NOT NULL,
  width_points  REAL NOT NULL,
  opacity       REAL NOT NULL,
  points        BLOB NOT NULL,   -- StrokePointCodec, sayfa puntosu
  updated_at    INTEGER NOT NULL
);
CREATE INDEX index_pdf_annotation_document_key_page_index_z
  ON pdf_annotation (document_key, page_index, z);
```

- Açıklama ekleme belge + sayfa + z ile tek satır yazar; geri alma o satırı siler. Aynı PDF yeniden açıldığında kayıtlar sayfa ve z sırasıyla geri yüklenir.
- `MIGRATION_2_3` yalnız bu tabloyu/indeksi ekler; mevcut tablolar değişmez.

## 5. Diğer varlıklar (özet)

| Tablo | Ana alanlar |
| --- | --- |
| `folder` | id, parent_id, name, position |
| `template` | id, name, kind, size, background_ref, built_in |
| `tag` | id, name, color |
| `notebook_tag` | notebook_id, tag_id |
| `bookmark` | id, page_id, y, label |
| `source_ref` | id, notebook_id, kind (pdf/web), uri, page_no, accessed_at, title |
| `task` | id, title, state, priority, due_at, source_note_id, source_page_id, external_id |
| `link` | id, from_note_id, to_note_id, kind |
| `audio_take` | id, page_id, file_ref, started_at, duration |
| `stroke_time_anchor` | id, stroke_id, audio_take_id, offset_ms |
| `page_version` | id, page_id, version, snapshot_ref, created_at |
| `pdf_annotation` | uygulandı, §4.1 |

## 6. Dosya tabanlı veriler

- PDF kaynağı: SAF üzerinden geçici okunur, uygulama dizinine kopyalanmaz. Açıklamalar `pdf_annotation` tablosunda, PDF içerik SHA-256'sı anahtarıyla saklanır.
- Görseller ve ses kayıtları: dosya yolu veritabanında, içerik dosyada.
- Yedek: `.smartnote` paketi (ZIP) = `manifest.json` + `database/smartnote.sqlite` + `files/` altındaki sayfa zeminleri; manifest paket/şema sürümü, SHA-256, boyut, sayımlar ve dosya listesini taşır. Veritabanı `VACUUM INTO` ile tutarlı alınır; geri yükleme doğrulamadan sonra tek işlemde kopyalar ve zemin yollarını yeni cihaza eşler.

## 7. Göç ve sürümleme

- Şema sürümü `manifest.json` içinde tutulur; uygulama veritabanı şu an v5'tir (`MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5`). Room şema JSON'ları `core/database/schemas` altında sürümlenir.
- Her migration için eski şema → yeni şema → veri bütünlüğü kontrolü hedeflenir; `MigrationTest` v1→v2 ve v2→v3 göçlerini `MigrationTestHelper` ile gerçek şema dosyaları üzerinden doğrular; v2→v3 testi eski defter/sayfa satırlarının korunduğunu ve yeni `pdf_annotation` tablosunun yazılabilir olduğunu kontrol eder.
- Stroke biçimi sürümlenir; eski defterler açılabilir kalır.
