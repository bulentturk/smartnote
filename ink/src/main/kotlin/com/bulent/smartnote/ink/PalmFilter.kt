package com.bulent.smartnote.ink

/**
 * Avuç içi reddi (palm rejection).
 *
 * Kural: kalem ekrandayken gelen dokunmalar yok sayılır; kalem kalktıktan sonra
 * [suppressionMillis] boyunca da yok sayılır (avucun kalemle birlikte kalkması gecikir).
 * Avuç içi hareketi kalemin kalkmasına yol açmadığı için `onStylusMove` yalnızca
 * kalem basılıyken son görülme zamanını tazeler.
 *
 * Parmakla çizim varsayılan olarak açıktır ([allowFingerDrawing]); kalem kullanılan bir
 * oturumda bu süre boyunca parmak çizmez, böylece yazarken elin değmesi çizgi bırakmaz.
 */
class PalmFilter(
    private val suppressionMillis: Long = 1_500L,
    private val allowFingerDrawing: Boolean = true,
) {
    private var stylusDown: Boolean = false
    private var lastStylusAt: Long? = null

    fun onStylusDown(atMillis: Long) {
        stylusDown = true
        lastStylusAt = atMillis
    }

    fun onStylusMove(atMillis: Long) {
        if (stylusDown) lastStylusAt = atMillis
    }

    fun onStylusUp(atMillis: Long) {
        stylusDown = false
        lastStylusAt = atMillis
    }

    fun reset() {
        stylusDown = false
        lastStylusAt = null
    }

    fun shouldAccept(tool: PointerTool, atMillis: Long): Boolean {
        return when (tool) {
            PointerTool.STYLUS -> true
            PointerTool.ERASER -> true
            PointerTool.UNKNOWN -> false
            PointerTool.FINGER -> acceptFinger(atMillis)
        }
    }

    private fun acceptFinger(atMillis: Long): Boolean {
        if (!allowFingerDrawing) return false
        if (stylusDown) return false
        val last = lastStylusAt ?: return true
        return atMillis - last > suppressionMillis
    }
}
