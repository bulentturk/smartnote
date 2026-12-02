package com.bulent.smartnote.core.model

/**
 * Tek bir mürekkep noktası (bkz. docs/DATA-MODEL.md §2.1).
 *
 * Alanlar kodek ile sabit boyutlu kayıt olarak yazılır:
 * [x] ve [y] IEEE-754 `Float` (32 bit), [pressure] `UInt16`, [tiltX]/[tiltY] `Int8`,
 * [t] stroke başına göreli zaman `UInt16` (ms).
 *
 * İşaretsiz aralıklar Kotlin'de `Int` olarak taşınır ve [init] içinde doğrulanır;
 * kodek yazarken/sonra okurken 16 bit'e indirir.
 */
data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Int = MAX_PRESSURE,
    val tiltX: Int = 0,
    val tiltY: Int = 0,
    val t: Int = 0,
) {
    init {
        require(x.isFinite() && y.isFinite()) { "Nokta koordinatı sonlu olmalı: x=$x y=$y" }
        require(pressure in 0..MAX_PRESSURE) { "Basınç 0..$MAX_PRESSURE aralığında olmalı: $pressure" }
        require(tiltX in MIN_TILT..MAX_TILT) { "tiltX $MIN_TILT..$MAX_TILT aralığında olmalı: $tiltX" }
        require(tiltY in MIN_TILT..MAX_TILT) { "tiltY $MIN_TILT..$MAX_TILT aralığında olmalı: $tiltY" }
        require(t in 0..MAX_TIME_MS) { "Göreli zaman 0..$MAX_TIME_MS ms aralığında olmalı: $t" }
    }

    companion object {
        const val MAX_PRESSURE: Int = 0xFFFF
        const val MIN_TILT: Int = -128
        const val MAX_TILT: Int = 127
        const val MAX_TIME_MS: Int = 0xFFFF

        /** Basınç/eğim bilgisi olmayan kalemler için varsayılan nokta. */
        val Origin: StrokePoint = StrokePoint(x = 0f, y = 0f)
    }
}
