package com.bulent.smartnote.core.model

/** Şablon türü; zemin çizimi [TemplateKind] üzerinden yapılır (Faz 2). */
enum class TemplateKind(val storageKey: String) {
    BLANK("blank"),
    RULED("ruled"),
    GRID("grid"),
    DOT("dot"),
    CORNELL("cornell"),
    ENGINEERING("engineering"),
    ISOMETRIC("isometric"),
    DAILY_PLANNER("daily-planner"),
    WEEKLY_PLANNER("weekly-planner"),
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
    /** Günlük/haftalık plan şablonu mu? Plan tarihi yalnız bunlarda saklanır. */
    val isPlanner: Boolean
        get() = kind == TemplateKind.DAILY_PLANNER || kind == TemplateKind.WEEKLY_PLANNER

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

        val Ruled: PageTemplate = builtIn(
            id = "ruled-a4",
            name = "Çizgili",
            kind = TemplateKind.RULED,
        )

        val Grid: PageTemplate = builtIn(
            id = "grid-a4",
            name = "Kareli",
            kind = TemplateKind.GRID,
        )

        val Dot: PageTemplate = builtIn(
            id = "dot-a4",
            name = "Noktalı",
            kind = TemplateKind.DOT,
        )

        val Cornell: PageTemplate = builtIn(
            id = "cornell-a4",
            name = "Cornell",
            kind = TemplateKind.CORNELL,
        )

        val Engineering: PageTemplate = builtIn(
            id = "engineering-a4",
            name = "Mühendislik",
            kind = TemplateKind.ENGINEERING,
        )

        val Isometric: PageTemplate = builtIn(
            id = "isometric-a4",
            name = "İzometrik",
            kind = TemplateKind.ISOMETRIC,
        )

        val DailyPlanner: PageTemplate = builtIn(
            id = "daily-planner-a4",
            name = "Günlük plan",
            kind = TemplateKind.DAILY_PLANNER,
        )

        val WeeklyPlanner: PageTemplate = builtIn(
            id = "weekly-planner-a4",
            name = "Haftalık plan",
            kind = TemplateKind.WEEKLY_PLANNER,
        )

        /** Kütüphane seçicide gösterilen yerleşik şablonlar. */
        val builtIns: List<PageTemplate> = listOf(
            Blank,
            Ruled,
            Grid,
            Dot,
            Cornell,
            Engineering,
            Isometric,
            DailyPlanner,
            WeeklyPlanner,
        )

        fun fromId(id: String): PageTemplate? = builtIns.firstOrNull { it.id == id }

        private fun builtIn(id: String, name: String, kind: TemplateKind) = PageTemplate(
            id = id,
            name = name,
            kind = kind,
            widthPx = DEFAULT_WIDTH_PX,
            heightPx = DEFAULT_HEIGHT_PX,
            builtIn = true,
        )
    }
}
