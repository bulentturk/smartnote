package com.bulent.smartnote.core.model

import java.util.UUID

/*
 * Kalıcı kimlikler. Veritabanında ve yedekte metin (UUID v4) olarak saklanır;
 * böylece Room, JSON manifest ve dışa aktarma aynı biçimi paylaşır.
 */

@JvmInline
value class NotebookId(val value: String) {
    override fun toString(): String = value

    companion object {
        fun random(): NotebookId = NotebookId(UUID.randomUUID().toString())
        fun of(value: String): NotebookId = NotebookId(value)
    }
}

@JvmInline
value class PageId(val value: String) {
    override fun toString(): String = value

    companion object {
        fun random(): PageId = PageId(UUID.randomUUID().toString())
        fun of(value: String): PageId = PageId(value)
    }
}

@JvmInline
value class LayerId(val value: String) {
    override fun toString(): String = value

    companion object {
        fun random(): LayerId = LayerId(UUID.randomUUID().toString())
        fun of(value: String): LayerId = LayerId(value)
    }
}

@JvmInline
value class StrokeId(val value: String) {
    override fun toString(): String = value

    companion object {
        fun random(): StrokeId = StrokeId(UUID.randomUUID().toString())
        fun of(value: String): StrokeId = StrokeId(value)
    }
}

@JvmInline
value class FolderId(val value: String) {
    override fun toString(): String = value

    companion object {
        fun random(): FolderId = FolderId(UUID.randomUUID().toString())
        fun of(value: String): FolderId = FolderId(value)
    }
}
