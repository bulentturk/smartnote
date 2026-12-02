package com.bulent.smartnote.core.model

/** Defter türü: sayfalı defter veya sonsuz tuval. */
enum class NotebookKind(val storageKey: String) {
    PAGED("paged"),
    INFINITE("infinite"),
    ;

    companion object {
        fun fromStorageKey(key: String): NotebookKind? = entries.firstOrNull { it.storageKey == key }
    }
}

/**
 * Defter. [deletedAt] dolu ise geri dönüşüm kutusundadır, [archivedAt] dolu ise arşivdedir;
 * ikisi de `null` ise kütüphanede görünür.
 */
data class Notebook(
    val id: NotebookId,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val kind: NotebookKind = NotebookKind.PAGED,
    val folderId: FolderId? = null,
    val coverRef: String? = null,
    val isEncrypted: Boolean = false,
    val isFavorite: Boolean = false,
    val deletedAt: Long? = null,
    val archivedAt: Long? = null,
) {
    init {
        require(title.isNotBlank()) { "Defter başlığı boş olamaz" }
    }

    val isInTrash: Boolean get() = deletedAt != null
    val isArchived: Boolean get() = archivedAt != null
}
