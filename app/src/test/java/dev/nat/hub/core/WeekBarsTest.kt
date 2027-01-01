package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class WeekBarsTest {
    private val oct = YearMonth.of(2026, 10)
    private val weeks = WeekLogic.weeksOfMonth(oct)          // minggu 1: Sen 28 Sep .. Min 4 Okt
    private val min = 60_000L

    @Test fun hariDiLuarBulanDiredupkanDanTidakDihitungWalauAdaData() {
        val w = weeks[0]
        val data = mapOf(LocalDate.of(2026, 9, 30) to 99 * min, LocalDate.of(2026, 10, 1) to 10 * min)
        val bars = WeekBars.of(w, data, LocalDate.of(2026, 10, 25))
        assertEquals(BarKind.OUTSIDE, bars[2].kind); assertEquals(0L, bars[2].ms)
        assertEquals(BarKind.ACTIVE, bars[3].kind); assertEquals(1f, bars[3].fraction, 0f)   // 99 mnt di luar bulan tidak menjadi pembanding
    }

    @Test fun hariMendatangPilDatarDanTidakBisaDiketuk() {
        val w = weeks[3]                                       // Sen 19 .. Min 25 Okt
        val bars = WeekBars.of(w, mapOf(LocalDate.of(2026, 10, 19) to 5 * min), LocalDate.of(2026, 10, 21))
        assertEquals(BarKind.FUTURE, bars[3].kind); assertFalse(bars[3].selectable)
        assertEquals(BarKind.FUTURE, bars[6].kind)
    }

    @Test fun hariLaluTanpaDataTitikTapiBisaDiketuk() {
        val bars = WeekBars.of(weeks[3], emptyMap(), LocalDate.of(2026, 10, 25))
        assertTrue(bars.all { it.kind == BarKind.EMPTY && it.selectable })
    }

    @Test fun tinggiSebandingDenganHariTerpanjang() {
        val d = mapOf(LocalDate.of(2026, 10, 19) to 120 * min, LocalDate.of(2026, 10, 20) to 60 * min, LocalDate.of(2026, 10, 22) to 30 * min)
        val bars = WeekBars.of(weeks[3], d, LocalDate.of(2026, 10, 25))
        assertEquals(1.0, bars[0].fraction.toDouble(), 1e-6); assertEquals(0.5, bars[1].fraction.toDouble(), 1e-6)
        assertEquals(0.25, bars[3].fraction.toDouble(), 1e-6); assertEquals(0f, bars[2].fraction, 0f)
    }

    @Test fun hariIniDitandai() {
        val today = LocalDate.of(2026, 10, 23)
        val bars = WeekBars.of(weeks[3], mapOf(today to 7 * min), today)
        assertEquals(listOf(4), bars.indices.filter { bars[it].isToday })
        assertEquals(BarKind.ACTIVE, bars[4].kind)
    }

    @Test fun hariIniTanpaDataTetapDitandaiSebagaiTitik() {
        val today = LocalDate.of(2026, 10, 23)
        val b = WeekBars.of(weeks[3], emptyMap(), today)[4]
        assertTrue(b.isToday); assertEquals(BarKind.EMPTY, b.kind)
    }

    @Test fun mingguTerakhirBulanHariSesudahnyaDiluarBulan() {
        val last = weeks.last()                                // Sen 26 .. Min 1 Nov
        val bars = WeekBars.of(last, mapOf(LocalDate.of(2026, 11, 1) to 50 * min), LocalDate.of(2026, 11, 3))
        assertEquals(BarKind.OUTSIDE, bars[6].kind); assertEquals(0L, bars[6].ms)
        assertEquals(7, bars.size)
    }

    @Test fun bulanLaluSemuaHariDiBulanSudahLewat() {
        val bars = WeekBars.of(WeekLogic.weeksOfMonth(YearMonth.of(2026, 9))[2], mapOf(LocalDate.of(2026, 9, 15) to 3 * min), LocalDate.of(2026, 10, 26))
        assertTrue(bars.none { it.kind == BarKind.FUTURE })
        assertEquals(BarKind.ACTIVE, bars[1].kind)
    }
}
