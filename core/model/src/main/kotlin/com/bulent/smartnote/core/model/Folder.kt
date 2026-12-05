package com.bulent.smartnote.core.model

/**
 * Klasör. [parentId] dolu ise başka bir klasörün içindedir; `null` ise kütüphane kökündedir.
 * Böylece klasörler iç içe kurulabilir. Başlık boş olamaz.
 */
data class Folder(
    val id: FolderId,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val parentId: FolderId? = null,
) {
    init {
        require(title.isNotBlank()) { "Klasör başlığı boş olamaz" }
    }
}
