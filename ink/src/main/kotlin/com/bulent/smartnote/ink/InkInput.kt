package com.bulent.smartnote.ink

/** Girdiyi üreten işaretçi türü. */
enum class PointerTool {
    STYLUS,
    FINGER,
    ERASER,
    UNKNOWN,
}

/**
 * Tek bir mürekkep örneği. Compose [androidx.compose.ui.input.pointer.PointerInputChange]
 * alanlarından üretilir; `:core:model`e bağımlı olmayan ham veridir, böylece toplayıcı
 * Android çalışma zamanı olmadan test edilebilir.
 */
data class InkSample(
    val x: Float,
    val y: Float,
    val pressure: Float,
    val tiltX: Float,
    val tiltY: Float,
    val uptimeMillis: Long,
)
