package com.bulent.smartnote.search

import org.junit.Assert.assertEquals
import org.junit.Test

class TurkishNormalizerTest {

    @Test
    fun buyukIVeNoktaliIDogruKucultur() {
        assertEquals("ışık", TurkishNormalizer.lowercase("IŞIK"))
        assertEquals("istanbul", TurkishNormalizer.lowercase("İSTANBUL"))
        assertEquals("çğöüş", TurkishNormalizer.lowercase("ÇĞÖÜŞ"))
        assertEquals("iı", TurkishNormalizer.lowercase("İI"))
    }

    @Test
    fun bosluklarTekVeKirpilmisOlarakNormallesir() {
        assertEquals(
            "mühendislik notu",
            TurkishNormalizer.normalize("  Mühendislik\t notu\n"),
        )
    }

    @Test
    fun sorguTerimleriTekrarsizVeSinirlidir() {
        assertEquals(
            listOf("fizik", "matematik"),
            TurkishNormalizer.terms("Fizik, fizik; matematik!"),
        )
        assertEquals(
            TurkishNormalizer.MAX_TERMS,
            TurkishNormalizer.terms("a b c d e f g h i j k l").size,
        )
    }

    @Test
    fun kesmeIsaretiKelimeleriAyirir() {
        assertEquals(
            listOf("istanbul", "da"),
            TurkishNormalizer.terms("İstanbul'da"),
        )
    }
}
