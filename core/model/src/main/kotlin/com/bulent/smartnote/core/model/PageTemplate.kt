package com.bulent.smartnote.core.model

/** Şablon türü. Faz 1'de yalnız çizim zemini üretilir; karmaşık şablonlar Faz 2. */
enum class TemplateKind(val storageKey: String) {
    BLANK("blank"),
    RULED("ruled"),
    GRID("grid"),
    DOT("dot"),
    CORNELL("cornell"),
    ENGINEERING("engineering"),
    ISOMETRIC("isometric"),
    ;

    companion object {
        fun fromStorageKey(key: String): TemplateKind? = entries.firstOrNull { it.storageKey == key }
    }
}

/**
 * Sayfa şablonu. Yerleşik şablonlarda [backgroundRef] boştur ve zemin çizimle üretilir;
 * içe aktarılan (Samsung Notes PDF/görsel) zeminlerde [backgroundRef] uygulama içi dosya
 * referansıdır (bkz. ADR-0003).
 */
data class PageTemplate(
    val id: String,
    val name: String,
    val kind: TemplateKind,
    val widthPx: Int,
    val heightPx: Int,
    val builtIn: Boolean = false,
    val backgroundRef: String? = null,
) {
    init {
        require(id.isNotBlank()) { "Şablon kimliği boş olamaz" }
        require(widthPx > 0 && heightPx > 0) { "Şablon boyutu pozitif olmalı: ${widthPx}x$heightPx" }
    }

    companion object {
        /** Yeni defterlerde kullanılan varsayılan sayfa ölçüsü (A4 @ 160 dpi). */
        const val DEFAULT_WIDTH_PX = 1323
        const val DEFAULT_HEIGHT_PX = 1870

        val Blank: PageTemplate = PageTemplate(
            id = "blank-a4",
            name = "Boş",
            kind = TemplateKind.BLANK,
            widthPx = DEFAULT_WIDTH_PX,
            heightPx = DEFAULT_HEIGHT_PX,
            builtIn = true,
        )
    }
}
