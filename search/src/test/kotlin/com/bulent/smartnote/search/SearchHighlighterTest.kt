package com.bulent.smartnote.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchHighlighterTest {

    @Test
    fun eslesmeParcadaVurgulanir() {
        val snippet = SearchHighlighter.snippet(
            body = "mühendislik notları",
            terms = listOf("mühendislik"),
        )

        assertEquals("mühendislik notları", snippet.text)
        assertEquals(listOf(0 until 11), snippet.highlights)
        assertEquals("mühendislik", snippet.text.substring(snippet.highlights.single()))
    }

    @Test
    fun parcaBasiKirpilirsaVurguKayar() {
        val body = "x".repeat(100) + "fizik"

        val snippet = SearchHighlighter.snippet(body = body, terms = listOf("fizik"))

        assertTrue("Parça başı kırpılmalı: ${snippet.text}", snippet.text.startsWith("…"))
        val range = snippet.highlights.single()
        assertEquals("fizik", snippet.text.substring(range))
    }

    @Test
    fun eslesmeYoksaVurguOlmaz() {
        val snippet = SearchHighlighter.snippet(
            body = "hidrolik pompa",
            terms = listOf("mühendislik"),
        )

        assertTrue(snippet.highlights.isEmpty())
        assertEquals("hidrolik pompa", snippet.text)
    }

    @Test
    fun birdenFazlaTerimVurgulanir() {
        val snippet = SearchHighlighter.snippet(
            body = "fizik ve matematik notları",
            terms = listOf("fizik", "matematik"),
        )

        assertEquals(2, snippet.highlights.size)
        assertEquals(
            listOf("fizik", "matematik"),
            snippet.highlights.map { snippet.text.substring(it) },
        )
    }
}
