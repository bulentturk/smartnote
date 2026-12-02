package com.bulent.smartnote.pdf

import java.io.InputStream
import java.security.MessageDigest

/**
 * PDF içeriğinin SHA-256 parmak izi. Açıklamalar dosya adına veya SAF URI'sine değil içeriğe
 * bağlanır; aynı PDF farklı bir URI ile seçilse bile açıklamalar geri yüklenir.
 */
object PdfFingerprint {

    fun of(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read > 0) digest.update(buffer, 0, read)
        }
        return digest.digest().toHex()
    }
}

private const val HEX = "0123456789abcdef"

private fun ByteArray.toHex(): String = buildString(size * 2) {
    for (byte in this@toHex) {
        val value = byte.toInt() and 0xFF
        append(HEX[value ushr 4])
        append(HEX[value and 0x0F])
    }
}
