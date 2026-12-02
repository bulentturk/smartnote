package com.bulent.smartnote.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokePointCodecTest {

    private fun point(
        x: Float = 10.5f,
        y: Float = -4.25f,
        pressure: Int = 32768,
        tiltX: Int = -10,
        tiltY: Int = 12,
        t: Int = 16,
    ) = StrokePoint(x = x, y = y, pressure = pressure, tiltX = tiltX, tiltY = tiltY, t = t)

    @Test
    fun `bos liste kodlanip cozulebilir`() {
        val encoded = StrokePointCodec.encode(emptyList())

        assertEquals(StrokePointCodec.HEADER_SIZE, encoded.size)
        assertTrue(StrokePointCodec.decode(encoded).isEmpty())
    }

    @Test
    fun `tek nokta basinc egim ve zamanla birebir geri doner`() {
        val original = point(pressure = 41234, tiltX = -128, tiltY = 127, t = 65535)

        val decoded = StrokePointCodec.decode(StrokePointCodec.encode(listOf(original)))

        assertEquals(listOf(original), decoded)
        assertEquals(41234L, decoded.single().pressure.toLong())
        assertEquals(-128, decoded.single().tiltX)
        assertEquals(127, decoded.single().tiltY)
        assertEquals(65535L, decoded.single().t.toLong())
    }

    @Test
    fun `koordinatlar kayipsiz geri doner`() {
        val coordinates = listOf(
            0f, -0f, 1f, -1f, 123.456f, -78.9f, 0.1f, Float.MIN_VALUE, Float.MAX_VALUE,
            1323f, 1870f,
        )

        val original = coordinates.mapIndexed { index, value ->
            point(x = value, y = -value, t = index)
        }

        val decoded = StrokePointCodec.decode(StrokePointCodec.encode(original))

        assertEquals(original, decoded)
        assertArrayEquals(
            original.map { it.x }.toFloatArray(),
            decoded.map { it.x }.toFloatArray(),
            0f,
        )
    }

    @Test
    fun `cok nokta sirasini ve sayisini korur`() {
        val original = (0 until 500).map { index ->
            point(
                x = index * 0.5f,
                y = index * -0.25f,
                pressure = index * 131 % (StrokePoint.MAX_PRESSURE + 1),
                tiltX = (index % 256) - 128,
                tiltY = 127 - (index % 256),
                t = index * 7 % (StrokePoint.MAX_TIME_MS + 1),
            )
        }

        val decoded = StrokePointCodec.decode(StrokePointCodec.encode(original))

        assertEquals(original.size, decoded.size)
        assertEquals(original, decoded)
    }

    @Test
    fun `kodlanmis boyut baslik arti kayit boyutudur`() {
        assertEquals(5, StrokePointCodec.HEADER_SIZE)
        assertEquals(14, StrokePointCodec.RECORD_SIZE)
        assertEquals(5, StrokePointCodec.encode(emptyList()).size)
        assertEquals(19, StrokePointCodec.encode(listOf(point())).size)
        assertEquals(5 + 14 * 100, StrokePointCodec.encode(List(100) { point() }).size)
        assertEquals(5 + 14 * 100, StrokePointCodec.encodedSize(100))
    }

    @Test
    fun `baslik surum baytini tasir`() {
        val encoded = StrokePointCodec.encode(listOf(point()))

        assertEquals(StrokePointCodec.VERSION, encoded[0].toInt() and 0xFF)
        assertEquals(1, encoded[0].toInt() and 0xFF)
    }

    @Test
    fun `sinir degerleri geri doner`() {
        val original = listOf(
            point(pressure = 0, tiltX = -128, tiltY = -128, t = 0),
            point(pressure = 65535, tiltX = 127, tiltY = 127, t = 65535),
        )

        val decoded = StrokePointCodec.decode(StrokePointCodec.encode(original))

        assertEquals(original, decoded)
        assertEquals(0L, decoded[0].pressure.toLong())
        assertEquals(65535L, decoded[1].pressure.toLong())
    }

    @Test
    fun `kesik veri reddedilir`() {
        val encoded = StrokePointCodec.encode(List(3) { point() })

        assertThrows(IllegalArgumentException::class.java) {
            StrokePointCodec.decode(encoded.copyOf(encoded.size - 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            StrokePointCodec.decode(encoded.copyOf(4))
        }
        assertThrows(IllegalArgumentException::class.java) {
            StrokePointCodec.decode(ByteArray(0))
        }
    }

    @Test
    fun `fazla bayt reddedilir`() {
        val encoded = StrokePointCodec.encode(listOf(point()))

        assertThrows(IllegalArgumentException::class.java) {
            StrokePointCodec.decode(encoded + ByteArray(14))
        }
    }

    @Test
    fun `bilinmeyen surum reddedilir`() {
        val encoded = StrokePointCodec.encode(listOf(point()))
        encoded[0] = 9

        assertThrows(IllegalArgumentException::class.java) {
            StrokePointCodec.decode(encoded)
        }
    }

    @Test
    fun `stroke icindeki noktalar kodlanip cozulebilir`() {
        val points = List(64) { index -> point(x = index.toFloat(), t = index) }
        val stroke = Stroke(
            id = StrokeId.of("stroke-1"),
            pageId = PageId.of("page-1"),
            layerId = LayerId.of("layer-1"),
            tool = Tool.BALLPOINT,
            colorArgb = 0xFF1B1B1B.toInt(),
            widthPx = 2.5f,
            points = points,
            z = 3,
        )

        assertEquals(64, stroke.pointCount)
        assertEquals(points, StrokePointCodec.decode(stroke.encodedPoints()))
        assertEquals(Bounds(left = 0f, top = -4.25f, right = 63f, bottom = -4.25f), stroke.bounds)
    }

    @Test
    fun `noktasiz stroke icin sinirlayici kutu yoktur`() {
        assertNull(Bounds.of(emptyList()))
    }

    @Test
    fun `aralik disi alanlar reddedilir`() {
        assertThrows(IllegalArgumentException::class.java) { point(pressure = -1) }
        assertThrows(IllegalArgumentException::class.java) { point(pressure = 65536) }
        assertThrows(IllegalArgumentException::class.java) { point(tiltX = -129) }
        assertThrows(IllegalArgumentException::class.java) { point(tiltY = 128) }
        assertThrows(IllegalArgumentException::class.java) { point(t = -1) }
        assertThrows(IllegalArgumentException::class.java) { point(t = 65536) }
        assertThrows(IllegalArgumentException::class.java) { point(x = Float.NaN) }
        assertThrows(IllegalArgumentException::class.java) { point(y = Float.POSITIVE_INFINITY) }
    }

    @Test
    fun `arac ve tur anahtarlari kararli`() {
        assertEquals(Tool.BALLPOINT, Tool.fromStorageKey("ballpoint"))
        assertEquals(Tool.HIGHLIGHTER, Tool.fromStorageKey("highlighter"))
        assertNull(Tool.fromStorageKey("bilinmeyen"))
        assertEquals(NotebookKind.PAGED, NotebookKind.fromStorageKey("paged"))
        assertEquals(TemplateKind.CORNELL, TemplateKind.fromStorageKey("cornell"))
        assertNull(TemplateKind.fromStorageKey("bilinmeyen"))
    }
}
