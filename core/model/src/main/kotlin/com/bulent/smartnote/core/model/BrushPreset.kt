package com.bulent.smartnote.core.model

/**
 * Bir aracın görünüm ayarları. Faz 1'de dört yerleşik ön ayar vardır; kullanıcı
 * ön ayarları Faz 2'de genişletilir. `pressureCurve` adı, profilin nasıl
 * uygulanacağını `:ink` modülüne bırakır (model yalnız adı taşır).
 */
data class BrushPreset(
    val id: String,
    val tool: Tool,
    val colorArgb: Int,
    val widthPx: Float,
    val opacity: Float = 1f,
    val pressureCurve: String? = null,
) {
    /** Genişliği [factor] ile ölçekler; renk, saydamlık ve basınç profili korunur. */
    fun scaled(factor: Float): BrushPreset {
        require(factor > 0f) { "Kalınlık çarpanı pozitif olmalı: $factor" }
        return copy(widthPx = widthPx * factor)
    }

    init {
        require(id.isNotBlank()) { "Ön ayar kimliği boş olamaz" }
        require(widthPx > 0f) { "Kalınlık pozitif olmalı: $widthPx" }
        require(opacity in 0f..1f) { "Saydamlık 0..1 aralığında olmalı: $opacity" }
    }

    companion object {
        const val BALLPOINT = "ballpoint"
        const val PENCIL = "pencil"
        const val HIGHLIGHTER = "highlighter"
        const val MARKER = "marker"
        const val FOUNTAIN = "fountain"

        private const val INK_BLACK = 0xFF1B1B1B.toInt()
        private const val GRAPHITE = 0xFF3A3A3A.toInt()
        private const val HIGHLIGHT_YELLOW = 0xFFFFD54F.toInt()

        fun ballpoint(colorArgb: Int = INK_BLACK): BrushPreset = BrushPreset(
            id = BALLPOINT,
            tool = Tool.BALLPOINT,
            colorArgb = colorArgb,
            widthPx = 2.5f,
            opacity = 1f,
            pressureCurve = "ballpoint",
        )

        fun pencil(colorArgb: Int = GRAPHITE): BrushPreset = BrushPreset(
            id = PENCIL,
            tool = Tool.PENCIL,
            colorArgb = colorArgb,
            widthPx = 1.5f,
            opacity = 0.85f,
            pressureCurve = "pencil",
        )

        fun highlighter(colorArgb: Int = HIGHLIGHT_YELLOW): BrushPreset = BrushPreset(
            id = HIGHLIGHTER,
            tool = Tool.HIGHLIGHTER,
            colorArgb = colorArgb,
            widthPx = 18f,
            opacity = 0.35f,
            pressureCurve = null,
        )

        fun marker(colorArgb: Int = INK_BLACK): BrushPreset = BrushPreset(
            id = MARKER,
            tool = Tool.MARKER,
            colorArgb = colorArgb,
            widthPx = 6f,
            opacity = 1f,
            pressureCurve = null,
        )

        fun fountain(colorArgb: Int = INK_BLACK): BrushPreset = BrushPreset(
            id = FOUNTAIN,
            tool = Tool.FOUNTAIN,
            colorArgb = colorArgb,
            widthPx = 3f,
            opacity = 1f,
            pressureCurve = "fountain",
        )
    }
}
