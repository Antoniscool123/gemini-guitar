package com.aiguitarcoach

import com.aiguitarcoach.domain.TabParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabParserTest {

    @Test
    fun parsesAsciiGuitarTabIntoNormalizedNotes() {
        val tab = """
            E|--0--3--5--3--|
        """.trimIndent()
        val res = TabParser.parseAsciiOrJson(tab, title = "Smoke Intro")
        assertTrue(res.isSuccess)
        val ex = res.getOrThrow()
        assertEquals("Smoke Intro", ex.title)
        assertEquals(4, ex.notes.size)
        assertEquals(listOf(0, 3, 5, 3), ex.notes.map { it.fret })
        assertEquals(0.0, ex.notes.first().beat, 0.001)
    }

    @Test
    fun parsesMultiDigitFretsCorrectly() {
        val tab = "e|--10--12--|"
        val res = TabParser.parseAsciiOrJson(tab, title = "Lead")
        assertTrue(res.isSuccess)
        assertEquals(listOf(10, 12), res.getOrThrow().notes.map { it.fret })
    }

    @Test
    fun rejectsEmptyInput() {
        val res = TabParser.parseAsciiOrJson("   ")
        assertTrue(res.isFailure)
    }
}
