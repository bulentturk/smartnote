package com.bulent.smartnote.core.model

/** Düzenleyicide kalem aracıyla seçilebilen fırça türleri. */
enum class BrushKind {
    /** İnce, koyu mürekkep (varsayılan). */
    BALLPOINT,

    /** Kurşun kalem: ince, hafif saydam, basınca duyarlı. */
    PENCIL,

    /** Fosforlu kalem: geniş, saydam renk. */
    HIGHLIGHTER,

    /** Dolma kalem: orta kalınlıkta, basınca duyarlı mürekkep. */
    FOUNTAIN,
}

/** Kalınlık adımları; fırçanın taban genişliğinin çarpanıdır. */
enum class BrushWidth(val factor: Float) {
    THIN(0.7f),
    MEDIUM(1f),
    THICK(1.6f),
}

/** Seçilen fırça ve kalınlığın çizim ön ayarı. */
fun BrushKind.preset(width: BrushWidth): BrushPreset {
    val base = when (this) {
        BrushKind.BALLPOINT -> BrushPreset.ballpoint()
        BrushKind.PENCIL -> BrushPreset.pencil()
        BrushKind.HIGHLIGHTER -> BrushPreset.highlighter()
        BrushKind.FOUNTAIN -> BrushPreset.fountain()
    }
    return base.scaled(width.factor)
}
