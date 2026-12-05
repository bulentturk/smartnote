package com.bulent.smartnote.ink

/**
 * Sayfa görünümünün yakınlaştırma/kaydırma durumu.
 *
 * Ekran konumu = `ölçek * sayfa konumu + kaydırma`. Ölçek 1'de sayfa tüm görünümü kaplar;
 * büyütünce kaydırma, sayfanın görünümün dışına boşluk bırakmayacak biçimde sınırlanır.
 * Android çalışma zamanına bağlı olmadığı için JVM testleriyle doğrulanır.
 */
data class CanvasTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
) {

    /** [focalX], [focalY] ekran noktası sabit kalacak biçimde yakınlaştırır/uzaklaştırır. */
    fun zoomed(
        factor: Float,
        focalX: Float,
        focalY: Float,
        width: Float,
        height: Float,
    ): CanvasTransform {
        if (width <= 0f || height <= 0f || factor <= 0f) return this
        val target = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        if (target == scale) return this
        val ratio = target / scale
        return CanvasTransform(
            scale = target,
            offsetX = focalX - ratio * (focalX - offsetX),
            offsetY = focalY - ratio * (focalY - offsetY),
        ).clamped(width, height)
    }

    /**
     * İki parmaklı jesti uygular. [focalX]/[focalY] ve [panX]/[panY] sayfa (ölçek öncesi)
     * koordinatındadır; işaretçi konumlarını Compose katmanın içinde sayfa koordinatına
     * çevirdiği için önce ekran koordinatına dönüştürülür.
     */
    fun pinched(
        zoom: Float,
        panX: Float,
        panY: Float,
        focalX: Float,
        focalY: Float,
        width: Float,
        height: Float,
    ): CanvasTransform {
        if (width <= 0f || height <= 0f) return this
        val screenFocalX = scale * focalX + offsetX
        val screenFocalY = scale * focalY + offsetY
        return panned(panX * scale, panY * scale, width, height)
            .zoomed(zoom, screenFocalX, screenFocalY, width, height)
    }

    fun panned(dx: Float, dy: Float, width: Float, height: Float): CanvasTransform =
        if (width <= 0f || height <= 0f) {
            this
        } else {
            copy(offsetX = offsetX + dx, offsetY = offsetY + dy).clamped(width, height)
        }

    /** Ölçeği ve kaydırmayı görünüm sınırlarına oturtur. */
    fun clamped(width: Float, height: Float): CanvasTransform {
        if (width <= 0f || height <= 0f) return this
        val boundedScale = scale.coerceIn(MIN_SCALE, MAX_SCALE)
        return copy(
            scale = boundedScale,
            offsetX = offsetX.coerceIn(width * (1f - boundedScale), 0f),
            offsetY = offsetY.coerceIn(height * (1f - boundedScale), 0f),
        )
    }

    val isZoomed: Boolean get() = scale > MIN_SCALE

    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 6f

        /** Bir yakınlaştırma adımının çarpanı. */
        const val STEP = 1.5f
    }
}
