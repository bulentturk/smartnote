package com.bulent.smartnote.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FtsQueryTest {

    @Test
    fun terimlerTirnakliOnekSorgusunaDonusur() {
        assertEquals(
            "\"fizik\"* \"not\"*",
            FtsQuery.build(listOf("fizik", "not")),
        )
    }

    @Test
    fun bosTerimlerSorguUretmez() {
        assertNull(FtsQuery.build(emptyList()))
        assertNull(FtsQuery.build(listOf(" ", "")))
    }

    @Test
    fun tirnaklarKacirilir() {
        assertEquals("\"a\"\"b\"*", FtsQuery.build(listOf("a\"b")))
    }
}
