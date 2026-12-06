package com.bulent.smartnote.pdf

/**
 * Sayfa yönetimi (§6.3) planı: çıktı PDF'in sayfaları, kaynak belgelerdeki hangi sayfadan
 * geldiğiyle birlikte sırayla tutulur. Plan **saf veridir**; PDF G/Ç yapmaz, kaynak belgeye
 * dokunmaz. Yazma işi [PdfPageWriter] içindedir.
 *
 * Aynı kaynak sayfa planda birden çok kez yer alamaz; böylece bir sayfanın düzenlemeleri
 * (döndürme, kırpma) tek bir girdiye bağlıdır. Yeni sayfalar yalnızca belge sonuna eklenen
 * birleştirme sayfaları ya da araya konan boş sayfalardır.
 */
class PdfPagePlan private constructor(
    /** Çıktı sırasına göre sayfa girdileri. */
    val entries: List<PdfPlanEntry>,
    /** Kaynak belgelerin sayfa sayıları; 0 = açık PDF, sonrakiler birleştirilen PDF'ler. */
    val documentPageCounts: List<Int>,
) {

    init {
        require(documentPageCounts.isNotEmpty()) { "Plan en az bir kaynak belge içermeli" }
        documentPageCounts.forEach { count ->
            require(count >= 0) { "Kaynak sayfa sayısı negatif olamaz: $count" }
        }
        entries.forEach { entry ->
            when (val page = entry.page) {
                is PdfPlanPage.Source -> {
                    require(page.document in documentPageCounts.indices) {
                        "Kaynak belge aralık dışında: ${page.document}"
                    }
                    require(page.pageIndex in 0 until documentPageCounts[page.document]) {
                        "Kaynak sayfa aralık dışında: ${page.pageIndex}"
                    }
                }

                is PdfPlanPage.Blank -> Unit
            }
        }
    }

    val pageCount: Int get() = entries.size

    val documentCount: Int get() = documentPageCounts.size

    fun entryAt(index: Int): PdfPlanEntry {
        require(index in entries.indices) { "Plan sayfası aralık dışında: $index" }
        return entries[index]
    }

    /** [document] belgesindeki [pageIndex] sayfasının plan konumu; planda yoksa `null`. */
    fun indexOfSource(document: Int, pageIndex: Int): Int? = entries.indexOfFirst { entry ->
        val page = entry.page
        page is PdfPlanPage.Source && page.document == document && page.pageIndex == pageIndex
    }.takeIf { it >= 0 }

    /** Sayfayı siler. Son sayfa silinemez: PDF en az bir sayfa içermelidir. */
    fun delete(index: Int): PdfPagePlan {
        entryAt(index)
        require(entries.size > 1) { "Son sayfa silinemez" }
        return withEntries(entries.filterIndexed { i, _ -> i != index })
    }

    /** [from] sayfasını [to] konumuna taşır (ikisi de 0 tabanlı). */
    fun move(from: Int, to: Int): PdfPagePlan {
        entryAt(from)
        require(to in entries.indices) { "Hedef konum aralık dışında: $to" }
        if (from == to) return this
        val moved = entries.toMutableList()
        moved.add(to, moved.removeAt(from))
        return withEntries(moved)
    }

    /** Sayfayı 90°'lik adımlarla döndürür; [clockwise] `false` ise saat yönünün tersi. */
    fun rotate(index: Int, clockwise: Boolean): PdfPagePlan {
        val entry = entryAt(index)
        val next = normalizeRotation(entry.rotation + if (clockwise) 90 else -90)
        return withEntries(entries.toMutableList().also { it[index] = entry.copy(rotation = next) })
    }

    /** Sayfanın kırpma alanını ayarlar; [PdfCrop.FULL] kırpmayı kaldırır. */
    fun crop(index: Int, crop: PdfCrop): PdfPagePlan {
        val entry = entryAt(index)
        return withEntries(entries.toMutableList().also { it[index] = entry.copy(crop = crop) })
    }

    /**
     * [afterIndex] konumundan sonra boş bir sayfa ekler. [afterIndex] `-1` ise başa eklenir;
     * sayfa boyutu kaynak sayfanın döndürme öncesi boyutudur, boş sayfaya döndürme uygulanmaz.
     */
    fun insertBlank(afterIndex: Int, widthPoints: Int, heightPoints: Int): PdfPagePlan {
        require(afterIndex >= -1 && afterIndex < entries.size) {
            "Boş sayfa konumu aralık dışında: $afterIndex"
        }
        val blank = PdfPlanEntry(
            page = PdfPlanPage.Blank(widthPoints, heightPoints),
            rotation = 0,
        )
        val next = entries.toMutableList()
        next.add(afterIndex + 1, blank)
        return withEntries(next)
    }

    /** Yeni açılan bir PDF'in bütün sayfalarını belgenin sonuna ekler (birleştirme). */
    fun appendDocument(pageCount: Int): PdfPagePlan {
        require(pageCount > 0) { "Birleştirilecek PDF hiç sayfa içermiyor" }
        val document = documentPageCounts.size
        val appended = (0 until pageCount).map { PdfPlanEntry(PdfPlanPage.Source(document, it)) }
        return PdfPagePlan(entries + appended, documentPageCounts + pageCount)
    }

    /** Yalnızca [index] sayfasını içeren plan (\"bu sayfayı dışa aktar\"). */
    fun onlyPage(index: Int): PdfPagePlan = withEntries(listOf(entryAt(index)))

    /** Verilen kaynak sayfaları (0 tabanlı) çıktı sırasıyla içeren plan; sayfalar tekrarsız olmalı. */
    fun selecting(sourcePages: List<Int>): PdfPagePlan {
        require(sourcePages.isNotEmpty()) { "Dışa aktarılacak sayfa seçilmedi" }
        require(sourcePages.distinct().size == sourcePages.size) { "Sayfa birden çok kez seçilemez" }
        return withEntries(sourcePages.map { index -> entryAt(index) })
    }

    /** Verilen kaynak sayfaları (1 tabanlı, örn. `"1-3,5"`) çıktı sırasıyla içeren plan (bölme). */
    fun range(spec: String): PdfPagePlan = withEntries(
        PageRange.parse(spec, pageCount).map { number -> entryAt(number - 1) },
    )

    private fun withEntries(entries: List<PdfPlanEntry>): PdfPagePlan =
        PdfPagePlan(entries, documentPageCounts)

    companion object {

        /** Hiç sayfası olmayan plan; yalnızca belge açılmadan önceki durum içindir. */
        fun empty(): PdfPagePlan = PdfPagePlan(emptyList(), listOf(0))

        /** Tek belgenin bütün sayfalarını sırasıyla içeren kimlik planı. */
        fun of(pageCount: Int): PdfPagePlan {
            require(pageCount > 0) { "PDF hiç sayfa içermiyor" }
            return PdfPagePlan(
                entries = (0 until pageCount).map { PdfPlanEntry(PdfPlanPage.Source(0, it)) },
                documentPageCounts = listOf(pageCount),
            )
        }

        internal fun normalizeRotation(degrees: Int): Int {
            val normalized = ((degrees % 360) + 360) % 360
            require(normalized % 90 == 0) { "Döndürme 90°'nin katı olmalı: $degrees" }
            return normalized
        }
    }
}

/** Planda tek bir çıktı sayfası: kaynak sayfa veya boş sayfa + dönüşümler. */
data class PdfPlanEntry(
    val page: PdfPlanPage,
    /** Saat yönünde döndürme: 0, 90, 180, 270. */
    val rotation: Int = 0,
    val crop: PdfCrop = PdfCrop.FULL,
) {
    init {
        PdfPagePlan.normalizeRotation(rotation)
        require(crop.isValid) { "Kırpma alanı geçersiz: $crop" }
    }
}

/** Plan sayfasının kaynağı. */
sealed interface PdfPlanPage {

    /** [document] indeksli kaynak belgenin [pageIndex] sayfası (0 tabanlı). */
    data class Source(val document: Int, val pageIndex: Int) : PdfPlanPage

    /** Kaynak PDF'ten gelmeyen, verilen boyutta boş sayfa (punto). */
    data class Blank(val widthPoints: Int, val heightPoints: Int) : PdfPlanPage {
        init {
            require(widthPoints > 0 && heightPoints > 0) {
                "Boş sayfa boyutu pozitif olmalı: ${widthPoints}x$heightPoints"
            }
        }
    }
}

/**
 * Kırpma alanı, kaynak sayfanın **döndürme öncesi** boyutunun oranı olarak tutulur:
 * `left`/`top` sol üst köşeden, `right`/`bottom` sağ alt köşeden içeri girer; `right` ve `bottom`
 * dışlamalı üst sınırdır. Döndürme kırpmadan sonra uygulanır, yani kırpılan alan görünen yöne
 * taşınır. Varsayılan [FULL] tam sayfadır.
 */
data class PdfCrop(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    init {
        require(left in 0f..1f && top in 0f..1f && right in 0f..1f && bottom in 0f..1f) {
            "Kırpma oranları 0..1 aralığında olmalı: $this"
        }
        require(left < right && top < bottom) { "Kırpma alanı ters olamaz: $this" }
    }

    val widthFraction: Float get() = right - left

    val heightFraction: Float get() = bottom - top

    val isValid: Boolean get() = widthFraction > MIN_SIZE && heightFraction > MIN_SIZE

    val isFull: Boolean get() = this == FULL

    companion object {
        /** Kırpmadan sonra sayfa en az bu oranda kalmalı (yanlışlıkla boş sayfa üretmemek için). */
        const val MIN_SIZE: Float = 0.05f

        val FULL = PdfCrop()
    }
}

/** `"1-3,5"` biçimindeki 1 tabanlı sayfa aralığı. */
internal object PageRange {

    /** Aralığı sayfa numaralarına (1 tabanlı, artan) çevirir; geçersizse hata verir. */
    fun parse(spec: String, pageCount: Int): List<Int> {
        require(pageCount > 0) { "PDF hiç sayfa içermiyor" }
        val numbers = LinkedHashSet<Int>()
        spec.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }.forEach { part ->
            val bounds = part.split('-').map { it.trim() }
            when (bounds.size) {
                1 -> numbers += number(bounds[0], pageCount)
                2 -> {
                    val first = number(bounds[0], pageCount)
                    val last = number(bounds[1], pageCount)
                    require(first <= last) { "Aralık ters: $part" }
                    (first..last).forEach { numbers += it }
                }

                else -> throw IllegalArgumentException("Sayfa aralığı okunamadı: $part")
            }
        }
        require(numbers.isNotEmpty()) { "Sayfa aralığı boş" }
        return numbers.toList()
    }

    private fun number(text: String, pageCount: Int): Int {
        val value = text.toIntOrNull()
            ?: throw IllegalArgumentException("Sayfa numarası okunamadı: $text")
        require(value in 1..pageCount) { "Sayfa aralık dışında: $value" }
        return value
    }
}
