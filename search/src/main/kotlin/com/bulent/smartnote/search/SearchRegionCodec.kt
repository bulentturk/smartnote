package com.bulent.smartnote.search

import com.bulent.smartnote.core.model.Bounds
import java.nio.ByteBuffer

/** `search_doc.bbox` alanı: dört `Float` (sol, üst, sağ, alt), 16 bayt. */
internal object SearchRegionCodec {

    private const val SIZE = 16

    fun encode(bounds: Bounds?): ByteArray? {
        if (bounds == null) return null
        return ByteBuffer.allocate(SIZE)
            .putFloat(bounds.left)
            .putFloat(bounds.top)
            .putFloat(bounds.right)
            .putFloat(bounds.bottom)
            .array()
    }

    fun decode(blob: ByteArray?): Bounds? {
        if (blob == null || blob.size != SIZE) return null
        val buffer = ByteBuffer.wrap(blob)
        return Bounds(
            left = buffer.getFloat(),
            top = buffer.getFloat(),
            right = buffer.getFloat(),
            bottom = buffer.getFloat(),
        )
    }
}
