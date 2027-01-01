package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HistoryAggTest {
    private fun k(d: LocalDate, id: String) = "d:${d.toEpochDay()}:$id"
    private val d1 = LocalDate.of(2026, 9, 30)
    private val d2 = LocalDate.of(2026, 10, 1)
    private val d3 = LocalDate.of(2026, 10, 25)
    private val raw = mapOf(
        k(d1, "app:a") to 60_000L, k(d2, "app:a") to 120_000L, k(d3, "app:a") to 30_000L,
        k(d3, "j2me:t|v") to 90_000L, k(d3, "app:hidden") to 500_000L,
        "t:app:a" to 999L, "d:bukan-angka:x" to 5L, k(d2, "app:zero") to 0L,
    )
    private val ids = setOf("app:a", "j2me:t|v", "app:zero")

    @Test fun parseKunciIdBerisiTitikDua() {
        val e = HistoryAgg.parse("d:${d3.toEpochDay()}:emu:nes:tetris", 7L)!!
        assertEquals(d3, e.day); assertEquals("emu:nes:tetris", e.id); assertEquals(7L, e.ms)
    }

    @Test fun parseMenolakKunciRusakDanNolDanLuarRentang() {
        assertNull(HistoryAgg.parse("t:app:a", 5L)); assertNull(HistoryAgg.parse("d:abc:x", 5L))
        assertNull(HistoryAgg.parse("d:100:", 5L)); assertNull(HistoryAgg.parse("d:100:x", 0L))
        assertNull(HistoryAgg.parse("d:99999999999999:x", 5L))
    }

    @Test fun bulanPertamaDariDataGameTerlihatSaja() {
        assertEquals(YearMonth.of(2026, 9), HistoryAgg.firstMonth(raw, ids))
        assertNull(HistoryAgg.firstMonth(raw, setOf("app:hidden-lain")))
        assertNull(HistoryAgg.firstMonth(emptyMap(), ids))
    }

    @Test fun totalBulanHanyaBulanItuDanGameTerlihat() {
        val t = HistoryAgg.monthTotals(raw, YearMonth.of(2026, 10), ids)
        assertEquals(mapOf("app:a" to 150_000L, "j2me:t|v" to 90_000L), t)
        assertEquals(240_000L, t.values.sum())
    }

    @Test fun gameDiHideTidakMasukTotal() {
        val t = HistoryAgg.monthTotals(raw, YearMonth.of(2026, 10), ids)
        assertTrue("app:hidden" !in t)
    }

    @Test fun bulanTanpaDataKosong() {
        assertTrue(HistoryAgg.monthTotals(raw, YearMonth.of(2026, 8), ids).isEmpty())
    }

    @Test fun totalHarianRentangInklusif() {
        val m = HistoryAgg.dailyTotals(raw, d2, d3, ids)
        assertEquals(mapOf(d2 to 120_000L, d3 to 120_000L), m)
        assertEquals(mapOf(d1 to 60_000L), HistoryAgg.dailyTotals(raw, d1, d1, ids))
    }

    @Test fun totalPerTimeIdSatuHariHanyaGameTerlihat() {
        val m = HistoryAgg.dayByTimeId(raw, d3, ids)
        assertEquals(mapOf("app:a" to 30_000L, "j2me:t|v" to 90_000L), m)
        assertTrue(HistoryAgg.dayByTimeId(raw, LocalDate.of(2026, 10, 2), ids).isEmpty())
    }
}
