package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.RecognitionDao
import com.bulent.smartnote.core.database.entity.RecognitionResultEntity
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.RecognitionRecord
import java.util.UUID

/**
 * El yazısı tanıma sonuçları deposu. Her tanıma yeni bir kayıt olarak yazılır; sayfanın en son
 * sonucu `created_at` sırasına göre okunur. Kayıtlar cihazda kalır (bulut yok).
 */
class RecognitionRepository(private val recognitionDao: RecognitionDao) {

    fun listByPage(pageId: PageId): List<RecognitionRecord> =
        recognitionDao.listByPage(pageId).map { it.toModel() }

    fun latest(pageId: PageId): RecognitionRecord? =
        recognitionDao.listByPage(pageId).maxByOrNull { it.createdAt }?.toModel()

    /** Mürekkep değiştiğinde sayfanın tanıma sonuçlarını geçersiz kılar. */
    fun deleteByPage(pageId: PageId) = recognitionDao.deleteByPage(pageId)

    fun save(
        pageId: PageId,
        text: String,
        languageTag: String,
        strokeIds: List<String> = emptyList(),
        confidence: Double? = null,
        recognizerVersion: String,
        now: Long = System.currentTimeMillis(),
    ): RecognitionRecord {
        val entity = RecognitionResultEntity(
            id = UUID.randomUUID().toString(),
            pageId = pageId,
            strokeIds = strokeIds.joinToString(","),
            text = text,
            languageTag = languageTag,
            confidence = confidence,
            recognizerVer = recognizerVersion,
            createdAt = now,
            updatedAt = now,
        )
        recognitionDao.insert(entity)
        return entity.toModel()
    }
}
