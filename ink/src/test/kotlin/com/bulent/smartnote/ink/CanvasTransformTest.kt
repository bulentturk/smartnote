package com.bulent.smartnote.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasTransformTest {

    private val width = 200f
    private val height = 100f

    private fun CanvasTransform.screenX(pageX: Float): Float = scale * pageX + offsetX
    private fun CanvasTransform.screenY(pageY: Float): Float = scale * pageY + offsetY

    @Test
    fun odakNoktasiYakinlastirmadaYerindeKalir() {
        val focalX = 120f
        val focalY = 40f
        val before = CanvasTransform()
        val pageX = (focalX - before.offsetX) / before.scale
        val pageY = (focalY - before.offsetY) / before.scale

        val zoomed = before.zoomed(
            factor = CanvasTransform.STEP,
            focalX = focalX,
            focalY = focalY,
            width = width,
            height = height,
        )

        assertEquals(focalX, zoomed.screenX(pageX), 0.01f)
        assertEquals(focalY, zoomed.screenY(pageY), 0.01f)
        assertEquals(CanvasTransform.STEP, zoomed.scale, 0.001f)
    }

    @Test
    fun olcekAltVeUstSinirdaKalir() {
        var transform = CanvasTransform()
        repeat(10) {
            transform = transform.zoomed(CanvasTransform.STEP, 100f, 50f, width, height)
        }
        assertEquals(CanvasTransform.MAX_SCALE, transform.scale, 0.001f)

        repeat(20) {
            transform = transform.zoomed(1f / CanvasTransform.STEP, 100f, 50f, width, height)
        }
        assertEquals(CanvasTransform.MIN_SCALE, transform.scale, 0.001f)
        assertEquals(0f, transform.offsetX, 0.001f)
        assertEquals(0f, transform.offsetY, 0.001f)
    }

    @Test
    fun kaydirmaSayfayiBosluksuzSinirlar() {
        val zoomed = CanvasTransform(scale = 2f, offsetX = -100f, offsetY = -50f)

        val pushedTooFar = zoomed.panned(dx = 500f, dy = 500f, width = width, height = height)
        assertEquals(0f, pushedTooFar.offsetX, 0.001f)
        assertEquals(0f, pushedTooFar.offsetY, 0.001f)

        val pulledTooFar = zoomed.panned(dx = -500f, dy = -500f, width = width, height = height)
        assertEquals(-width, pulledTooFar.offsetX, 0.001f)
        assertEquals(-height, pulledTooFar.offsetY, 0.001f)
    }

    @Test
    fun odakliYakinlastirmaKaydirmayiDaGunceller() {
        val zoomed = CanvasTransform().zoomed(
            factor = 2f,
            focalX = 100f,
            focalY = 50f,
            width = width,
            height = height,
        )

        assertEquals(-100f, zoomed.offsetX, 0.001f)
        assertEquals(-50f, zoomed.offsetY, 0.001f)
        assertTrue(zoomed.isZoomed)
    }

    @Test
    fun ikiParmakYakinlastirmadaOdakYerindeKalir() {
        val focalX = 120f
        val focalY = 40f

        val pinched = CanvasTransform().pinched(
            zoom = 2f,
            panX = 0f,
            panY = 0f,
            focalX = focalX,
            focalY = focalY,
            width = width,
            height = height,
        )

        assertEquals(2f, pinched.scale, 0.001f)
        assertEquals(focalX, pinched.screenX(focalX), 0.01f)
        assertEquals(focalY, pinched.screenY(focalY), 0.01f)
    }

    @Test
    fun ikiParmakKaydirmaOlcekleCarpar() {
        val zoomed = CanvasTransform(scale = 2f, offsetX = -100f, offsetY = -50f)

        val moved = zoomed.pinched(
            zoom = 1f,
            panX = 10f,
            panY = 10f,
            focalX = 50f,
            focalY = 25f,
            width = width,
            height = height,
        )

        assertEquals(2f, moved.scale, 0.001f)
        assertEquals(-80f, moved.offsetX, 0.001f)
        assertEquals(-30f, moved.offsetY, 0.001f)
    }

    @Test
    fun ikiParmakJestAltSinirinAltinaInmez() {
        val pinched = CanvasTransform().pinched(
            zoom = 0.5f,
            panX = 0f,
            panY = 0f,
            focalX = 100f,
            focalY = 50f,
            width = width,
            height = height,
        )

        assertEquals(CanvasTransform.MIN_SCALE, pinched.scale, 0.001f)
        assertEquals(0f, pinched.offsetX, 0.001f)
        assertEquals(0f, pinched.offsetY, 0.001f)
    }

    @Test
    fun sifirBoyutluGorunumDurumuDegistirmez() {
        val transform = CanvasTransform(scale = 2f, offsetX = -10f)
        assertEquals(transform, transform.zoomed(2f, 0f, 0f, 0f, 0f))
        assertEquals(transform, transform.panned(10f, 10f, 0f, 0f))
        assertEquals(transform, transform.pinched(2f, 10f, 10f, 0f, 0f, 0f, 0f))
        assertFalse(CanvasTransform().isZoomed)
    }
}
