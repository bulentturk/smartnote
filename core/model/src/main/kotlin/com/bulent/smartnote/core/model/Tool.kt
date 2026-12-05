package com.bulent.smartnote.core.model

/**
 * Çizim aracı. [storageKey] veritabanında `stroke.tool` sütununa yazılan kararlı metindir;
 * enum adı değişse bile eski kayıtlar okunabilir kalır.
 */
enum class Tool(val storageKey: String) {
    BALLPOINT("ballpoint"),
    PENCIL("pencil"),
    HIGHLIGHTER("highlighter"),
    MARKER("marker"),
    FOUNTAIN("fountain"),
    ERASER("eraser"),
    ;

    companion object {
        fun fromStorageKey(key: String): Tool? = entries.firstOrNull { it.storageKey == key }
    }
}
