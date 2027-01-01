package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class WeekLogicTest {
    @Test fun oktober2026() {
        val w = WeekLogic.weeksOfMonth(YearMonth.of(2026, 10))
        assertEquals(5, w.size)
        assertEquals(LocalDate.of(2026, 9, 28), w[0].start)
        assertEquals(4, w[0].days.count { it.inMonth }) // 1-4 Okt
        assertFalse(w[0].days[0].inMonth)
        assertEquals(LocalDate.of(2026, 10, 26), w[4].start)
        assertEquals(6, w[4].days.count { it.inMonth }) // 26-31 Okt, 1 Nov di luar
        assertFalse(w[4].days[6].inMonth)
    }

    @Test fun semuaMingguSeninSampaiMinggu() {
        for (m in 1..12) for (week in WeekLogic.weeksOfMonth(YearMonth.of(2026, m))) {
            assertEquals(7, week.days.size)
            assertEquals(DayOfWeek.MONDAY, week.start.dayOfWeek)
            assertEquals(DayOfWeek.SUNDAY, week.days.last().date.dayOfWeek)
            assertTrue(week.days.any { it.inMonth })
        }
    }

    @Test fun bulanPasEmpatMinggu() {
        val w = WeekLogic.weeksOfMonth(YearMonth.of(2027, 2)) // 1 Feb 2027 = Senin, 28 hari
        assertEquals(4, w.size)
        assertTrue(w.all { wk -> wk.days.all { it.inMonth } })
    }

    @Test fun bulanMulaiMingguEnamMinggu() {
        val w = WeekLogic.weeksOfMonth(YearMonth.of(2026, 11)) // 1 Nov = Minggu, 30 Nov = Senin
        assertEquals(6, w.size)
        assertEquals(1, w[0].days.count { it.inMonth })
        assertEquals(1, w[5].days.count { it.inMonth })
    }

    @Test fun setiapHariBulanTepatSatuKali() {
        val m = YearMonth.of(2024, 2) // kabisat
        val inMonth = WeekLogic.weeksOfMonth(m).flatMap { it.days }.filter { it.inMonth }.map { it.date }
        assertEquals(29, inMonth.size)
        assertEquals(29, inMonth.toSet().size)
    }

    @Test fun mingguAwalDefault() {
        val oct = YearMonth.of(2026, 10)
        assertEquals(3, WeekLogic.defaultWeekIndex(oct, LocalDate.of(2026, 10, 20))) // minggu 19 Okt
        assertEquals(0, WeekLogic.defaultWeekIndex(oct, LocalDate.of(2026, 10, 1)))
        assertEquals(4, WeekLogic.defaultWeekIndex(oct, LocalDate.of(2026, 10, 31)))
        // bulan lalu: minggu terakhir
        assertEquals(4, WeekLogic.defaultWeekIndex(YearMonth.of(2026, 9), LocalDate.of(2026, 10, 20)))
    }

    @Test fun totalMingguMengabaikanHariDiLuarBulan() {
        val week = WeekLogic.weeksOfMonth(YearMonth.of(2026, 10))[0] // 28 Sep - 4 Okt
        val data = mapOf(
            LocalDate.of(2026, 9, 30) to 5_000L, // di luar bulan
            LocalDate.of(2026, 10, 1) to 1_000L,
            LocalDate.of(2026, 10, 3) to 2_000L,
        )
        assertEquals(3_000L, WeekLogic.weekTotalMs(week, data))
        assertEquals(0L, WeekLogic.weekTotalMs(week, emptyMap()))
    }
}
