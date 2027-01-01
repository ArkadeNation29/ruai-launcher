package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class MonthNavTest {
    private val cur = YearMonth.of(2026, 10)
    private val first = YearMonth.of(2026, 7)

    @Test fun tanpaDataHanyaBulanBerjalan() {
        assertEquals(cur, MonthNav.clamp(YearMonth.of(2025, 1), null, cur))
        assertFalse(MonthNav.canPrev(cur, null, cur))
        assertEquals(listOf(cur), MonthNav.options(null, cur))
    }

    @Test fun keDepanDikunciDiBulanBerjalan() {
        assertEquals(cur, MonthNav.clamp(YearMonth.of(2027, 3), first, cur))
        assertFalse(MonthNav.canNext(cur, cur))
        assertEquals(cur, MonthNav.next(cur, first, cur))
    }

    @Test fun mundurDibatasiAwalData() {
        assertEquals(first, MonthNav.clamp(YearMonth.of(2026, 1), first, cur))
        assertFalse(MonthNav.canPrev(first, first, cur))
        assertEquals(first, MonthNav.prev(first, first, cur))
    }

    @Test fun prevNextDiTengah() {
        val m = YearMonth.of(2026, 9)
        assertTrue(MonthNav.canPrev(m, first, cur)); assertTrue(MonthNav.canNext(m, cur))
        assertEquals(YearMonth.of(2026, 8), MonthNav.prev(m, first, cur))
        assertEquals(cur, MonthNav.next(m, first, cur))
    }

    @Test fun opsiUrutTurunDariBulanBerjalan() {
        assertEquals(listOf(cur, YearMonth.of(2026, 9), YearMonth.of(2026, 8), first), MonthNav.options(first, cur))
    }

    @Test fun dataPertamaDiMasaDepanDiabaikan() {
        assertEquals(cur, MonthNav.lowest(YearMonth.of(2027, 1), cur))
    }

    @Test fun kunciBolakBalikTermasukLintasTahun() {
        for (m in listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 12), YearMonth.of(1999, 6))) assertEquals(m, MonthNav.fromKey(MonthNav.key(m)))
        assertEquals(YearMonth.of(2026, 1), MonthNav.next(YearMonth.of(2025, 12), YearMonth.of(2025, 12), YearMonth.of(2026, 1)))
    }
}
