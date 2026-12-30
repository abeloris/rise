package es.rise

import es.rise.core.model.DumpFormat
import es.rise.core.model.DumpLayout
import es.rise.core.model.DumpPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DumpTest {
    @Test
    fun periods() {
        val may = DumpPeriod(2026, 5)
        assertEquals("Mayo 2026", may.title())
        assertTrue(LocalDate.of(2026, 5, 31) in may)
        assertFalse(LocalDate.of(2026, 6, 1) in may)
        assertEquals(DumpPeriod(2025, 12), DumpPeriod(2026, 1).previous())
        assertEquals("2008", DumpPeriod(2008).title())
        assertTrue(LocalDate.of(2008, 12, 31) in DumpPeriod(2008))
    }

    @Test
    fun pagesAreBalanced() {
        assertEquals(listOf(4, 3), DumpLayout.split(7, 6))
        assertEquals(listOf(6), DumpLayout.split(6, 6))
        assertEquals(List(3) { 1 }, DumpLayout.split(3, DumpLayout.perPage(DumpFormat.PUBLICACION, true)))
        assertEquals(emptyList<Int>(), DumpLayout.split(0, 6))
    }

    @Test
    fun mosaicRowsHoldEveryPhoto() {
        (1..6).forEach { n -> assertEquals(n, DumpLayout.rows(n).sum()) }
    }
}
