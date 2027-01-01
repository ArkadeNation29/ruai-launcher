package dev.nat.hub.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

data class DayCell(val date: LocalDate, val inMonth: Boolean)
data class Week(val days: List<DayCell>) {
    val start: LocalDate get() = days.first().date
}

/** D5 — minggu Senin–Minggu yang bersinggungan dengan bulan. */
object WeekLogic {
    fun weeksOfMonth(month: YearMonth): List<Week> {
        val last = month.atEndOfMonth()
        var monday = month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weeks = mutableListOf<Week>()
        while (!monday.isAfter(last)) {
            val start = monday
            weeks += Week((0..6).map { i ->
                val d = start.plusDays(i.toLong())
                DayCell(d, YearMonth.from(d) == month)
            })
            monday = monday.plusWeeks(1)
        }
        return weeks
    }

    /** Bulan berjalan: minggu yang memuat [today]. Bulan lain (lalu): minggu terakhir. */
    fun defaultWeekIndex(month: YearMonth, today: LocalDate): Int {
        val weeks = weeksOfMonth(month)
        if (YearMonth.from(today) == month) {
            val i = weeks.indexOfFirst { w -> w.days.any { it.date == today } }
            if (i >= 0) return i
        }
        return weeks.lastIndex
    }

    /** Total satu minggu; hari di luar bulan tidak dihitung walau ada datanya. */
    fun weekTotalMs(week: Week, dailyMs: Map<LocalDate, Long>): Long =
        week.days.filter { it.inMonth }.sumOf { dailyMs[it.date] ?: 0L }
}
