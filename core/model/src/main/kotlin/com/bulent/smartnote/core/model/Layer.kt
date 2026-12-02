package com.bulent.smartnote.core.model

/** Sayfa içindeki katman. [z] küçükten büyüğe doğru alttan üste çizilir. */
data class Layer(
    val id: LayerId,
    val pageId: PageId,
    val z: Int,
    val isLocked: Boolean = false,
    val opacity: Float = 1f,
) {
    init {
        require(opacity in 0f..1f) { "Saydamlık 0..1 aralığında olmalı: $opacity" }
    }
}
