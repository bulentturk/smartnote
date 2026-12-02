package com.bulent.smartnote.pdf

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PdfFingerprintTest {

    @Test
    fun bilinenIcerikStandartSha256Uretir() {
        val hash = PdfFingerprint.of(ByteArrayInputStream("abc".toByteArray()))

        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            hash,
        )
    }

    @Test
    fun ayniIcerikAyniParmakIziniVerir() {
        val first = PdfFingerprint.of(ByteArrayInputStream(ByteArray(5000) { (it % 251).toByte() }))
        val second = PdfFingerprint.of(ByteArrayInputStream(ByteArray(5000) { (it % 251).toByte() }))

        assertEquals(first, second)
        assertEquals(64, first.length)
    }

    @Test
    fun farkliIcerikFarkliParmakIziVerir() {
        val first = PdfFingerprint.of(ByteArrayInputStream("pdf-a".toByteArray()))
        val second = PdfFingerprint.of(ByteArrayInputStream("pdf-b".toByteArray()))

        assertNotEquals(first, second)
    }
}
