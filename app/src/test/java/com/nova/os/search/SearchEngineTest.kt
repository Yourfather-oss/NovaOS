package com.nova.os.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {
    private val items = listOf(
        Candidate("Chrome", "com.android.chrome", Kind.App),
        Candidate("Calculator", "calc", Kind.App),
        Candidate("Google Maps", "maps", Kind.App),
        Candidate("Buy milk", "1", Kind.Task),
    )

    @Test fun prefixBeatsSubstring() {
        val r = SearchEngine.rank("ch", items)
        assertEquals("Chrome", r.first().candidate.label)
    }

    @Test fun wordPrefixMatches() {
        assertEquals("Google Maps", SearchEngine.rank("maps", items).first().candidate.label)
        assertEquals("Buy milk", SearchEngine.rank("milk", items).first().candidate.label)
    }

    @Test fun fuzzyMatchesTightLetters() {
        assertTrue(SearchEngine.rank("chrm", items).any { it.candidate.label == "Chrome" })
        assertTrue(SearchEngine.rank("zzz", items).isEmpty())
    }

    @Test fun emptyQueryReturnsNothing() = assertTrue(SearchEngine.rank("  ", items).isEmpty())

    @Test fun calculator() {
        assertEquals(14.0, Calc.eval("2+3*4")!!, 1e-9)
        assertEquals(20.0, Calc.eval("(2+3)*4")!!, 1e-9)
        assertEquals(512.0, Calc.eval("2^3^2")!!, 1e-9)
        assertEquals(-3.0, Calc.eval("-1-2")!!, 1e-9)
        assertEquals("2.5", Calc.format(Calc.eval("5/2")!!))
        assertNull(Calc.eval("42"))
        assertNull(Calc.eval("1/0"))
        assertNull(Calc.eval("2+"))
        assertNull(Calc.eval("chrome"))
    }
}
