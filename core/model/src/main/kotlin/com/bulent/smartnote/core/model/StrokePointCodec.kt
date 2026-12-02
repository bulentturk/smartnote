package com.bulent.smartnote.core.model

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * [StrokePoint] dizisinin sürümlenmiş ikili biçimi (bkz. docs/DATA-MODEL.md §2.1 ve §7).
 *
 * Biçim v1 — little-endian:
 * ```
 * 0        : sürüm baytı (1)
 * 1..4     : nokta sayısı (Int32)
 * 5..      : nokta sayısı kadar 14 baytlık kayıt
 *            Float32 x, Float32 y, UInt16 basınç, Int8 tiltX, Int8 tiltY, UInt16 t
 * ```
 *
 * Her nokta aynı boyutta olduğu için toplu okuma/yazma ve rastgele erişim mümkündür.
 * Koordinatlar ham bit olarak saklanır: `Float` değerleri kayıpsız geri döner.
 */
object StrokePointCodec {

    /** Bu kodekin yazdığı biçimin sürümü. Biçim değişirse artırılır. */
    const val VERSION: Int = 1

    /** Sürüm baytı (1) + nokta sayısı (4). */
    const val HEADER_SIZE: Int = 5

    /** Tek nokta kaydı: 4 + 4 + 2 + 1 + 1 + 2. */
    const val RECORD_SIZE: Int = 14

    /** [pointCount] nokta için gereken toplam bayt sayısı. */
    fun encodedSize(pointCount: Int): Int {
        require(pointCount >= 0) { "Nokta sayısı negatif olamaz: $pointCount" }
        return HEADER_SIZE + pointCount * RECORD_SIZE
    }

    fun encode(points: List<StrokePoint>): ByteArray {
        val buffer = ByteBuffer.allocate(encodedSize(points.size)).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put(VERSION.toByte())
        buffer.putInt(points.size)
        for (point in points) {
            buffer.putFloat(point.x)
            buffer.putFloat(point.y)
            buffer.putShort(point.pressure.toShort())
            buffer.put(point.tiltX.toByte())
            buffer.put(point.tiltY.toByte())
            buffer.putShort(point.t.toShort())
        }
        return buffer.array()
    }

    /**
     * @throws IllegalArgumentException boş/kesik veri, bilinmeyen sürüm veya
     * nokta sayısıyla uyuşmayan uzunlukta çağrılırsa.
     */
    fun decode(bytes: ByteArray): List<StrokePoint> {
        require(bytes.size >= HEADER_SIZE) {
            "Mürekkep verisi çok kısa: ${bytes.size} bayt (en az $HEADER_SIZE)"
        }
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val version = buffer.get().toInt() and 0xFF
        require(version == VERSION) {
            "Desteklenmeyen nokta biçimi sürümü: $version (beklenen $VERSION)"
        }
        val count = buffer.getInt()
        require(count >= 0) { "Nokta sayısı negatif: $count" }
        val expected = encodedSize(count)
        require(bytes.size == expected) {
            "Mürekkep verisi $count nokta için $expected bayt olmalı, ${bytes.size} bayt geldi"
        }
        return List(count) {
            StrokePoint(
                x = buffer.float,
                y = buffer.float,
                pressure = buffer.short.toInt() and 0xFFFF,
                tiltX = buffer.get().toInt(),
                tiltY = buffer.get().toInt(),
                t = buffer.short.toInt() and 0xFFFF,
            )
        }
    }
}
