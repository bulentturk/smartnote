package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.PdfAnnotationDao
import com.bulent.smartnote.core.database.entity.PdfAnnotationEntity
import com.bulent.smartnote.core.model.StrokePoint

/**
 * Bir PDF sayfasına yazılmış vektörel açıklama. [documentKey] PDF içeriğinin SHA-256 parmak
 * izidir; böylece aynı dosya farklı bir SAF URI'siyle açılsa bile açıklamalar bulunur.
 * [z] sayfa içindeki çizim sırasıdır, [points] punto koordinatlarındadır.
 */
data class PdfAnnotationRecord(
    val documentKey: String,
    val pageIndex: Int,
    val z: Int,
    val colorArgb: Int,
    val widthPoints: Float,
    val opacity: Float,
    val points: List<StrokePoint>,
)

/**
 * PDF açıklamalarının kalıcı deposu. DAO'lar bloklayıcıdır; çağıran `Dispatchers.IO` kullanmalıdır.
 * Belge başına kayıtlar sayfa ve z sırasına göre okunur; açıklama ekleme/silme te tekil satır
 * üzerinde çalışır.
 */
class PdfAnnotationRepository(
    private val dao: PdfAnnotationDao,
    private val now: () -> Long = System::currentTimeMillis,
) {

    fun forDocument(documentKey: String): List<PdfAnnotationRecord> =
        dao.listByDocument(documentKey).map { it.toRecord() }

    fun add(record: PdfAnnotationRecord) {
        dao.insert(
            PdfAnnotationEntity(
                documentKey = record.documentKey,
                pageIndex = record.pageIndex,
                z = record.z,
                colorArgb = record.colorArgb,
                widthPoints = record.widthPoints,
                opacity = record.opacity,
                points = record.points,
                updatedAt = now(),
            ),
        )
    }

    fun remove(documentKey: String, pageIndex: Int, z: Int) =
        dao.deleteOne(documentKey, pageIndex, z)

    fun clear(documentKey: String) = dao.deleteByDocument(documentKey)
}

private fun PdfAnnotationEntity.toRecord(): PdfAnnotationRecord = PdfAnnotationRecord(
    documentKey = documentKey,
    pageIndex = pageIndex,
    z = z,
    colorArgb = colorArgb,
    widthPoints = widthPoints,
    opacity = opacity,
    points = points,
)
