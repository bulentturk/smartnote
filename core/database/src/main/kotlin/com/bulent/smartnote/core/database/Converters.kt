package com.bulent.smartnote.core.database

import androidx.room.TypeConverter
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.NotebookKind
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.core.model.StrokePointCodec
import com.bulent.smartnote.core.model.Tool
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Room tip dönüştürücüleri.
 *
 * Noktalar [StrokePointCodec] ile kodlanmış BLOB olarak saklanır (bkz. DATA-MODEL §2.1);
 * böylece her nokta sabit 14 bayttır ve okuma kayıpsızdır.
 */
class Converters {

    /*
     * Enum'lar veritabanında `storageKey` ile saklanır (docs/DATA-MODEL.md: 'paged', 'ballpoint').
     * Dönüştürücü olmadan Room enum'un Kotlin adını ('PAGED') yazar; bu da belgedeki biçimle
     * uyuşmaz ve eski kayıtlarla uyumsuzluk üretir.
     */

    @TypeConverter
    fun notebookKindToKey(kind: NotebookKind): String = kind.storageKey

    @TypeConverter
    fun keyToNotebookKind(key: String): NotebookKind =
        NotebookKind.fromStorageKey(key) ?: error("Bilinmeyen defter türü: $key")

    @TypeConverter
    fun toolToKey(tool: Tool): String = tool.storageKey

    @TypeConverter
    fun keyToTool(key: String): Tool =
        Tool.fromStorageKey(key) ?: error("Bilinmeyen araç: $key")

    @TypeConverter
    fun pointsToBlob(points: List<StrokePoint>): ByteArray = StrokePointCodec.encode(points)

    @TypeConverter
    fun blobToPoints(blob: ByteArray): List<StrokePoint> = StrokePointCodec.decode(blob)

    @TypeConverter
    fun boundsToBlob(bounds: Bounds?): ByteArray? {
        if (bounds == null) return null
        val buffer = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putFloat(bounds.left)
        buffer.putFloat(bounds.top)
        buffer.putFloat(bounds.right)
        buffer.putFloat(bounds.bottom)
        return buffer.array()
    }

    @TypeConverter
    fun blobToBounds(blob: ByteArray?): Bounds? {
        if (blob == null) return null
        require(blob.size == 16) { "Sınırlayıcı kutu 16 bayt olmalı: ${blob.size}" }
        val buffer = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN)
        return Bounds(
            left = buffer.float,
            top = buffer.float,
            right = buffer.float,
            bottom = buffer.float,
        )
    }
}
