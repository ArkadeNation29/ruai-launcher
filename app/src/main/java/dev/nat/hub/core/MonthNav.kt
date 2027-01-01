package dev.nat.hub.core

import java.time.YearMonth

/**
 * D1 — navigasi bulan Dashboard: ke depan dikunci (maksimal bulan berjalan), mundur dibatasi awal data.
 * [first] = bulan data pertama (null bila belum ada data → hanya bulan berjalan).
 */
object MonthNav {
    fun lowest(first: YearMonth?, current: YearMonth): YearMonth = if (first == null || first.isAfter(current)) current else first

    fun clamp(m: YearMonth, first: YearMonth?, current: YearMonth): YearMonth {
        val lo = lowest(first, current)
        return when {
            m.isAfter(current) -> current
            m.isBefore(lo) -> lo
            else -> m
        }
    }

    fun canPrev(m: YearMonth, first: YearMonth?, current: YearMonth): Boolean = clamp(m, first, current).isAfter(lowest(first, current))
    fun canNext(m: YearMonth, current: YearMonth): Boolean = m.isBefore(current)

    fun prev(m: YearMonth, first: YearMonth?, current: YearMonth): YearMonth = clamp(m.minusMonths(1), first, current)
    fun next(m: YearMonth, first: YearMonth?, current: YearMonth): YearMonth = clamp(m.plusMonths(1), first, current)

    /** Pilihan untuk pemilih bulan: dari bulan berjalan mundur sampai bulan data pertama. */
    fun options(first: YearMonth?, current: YearMonth): List<YearMonth> {
        val lo = lowest(first, current)
        val out = ArrayList<YearMonth>()
        var m = current
        while (!m.isBefore(lo)) { out.add(m); m = m.minusMonths(1) }
        return out
    }

    /** Kunci Int stabil untuk menyimpan bulan di state yang bisa disimpan (rememberSaveable). */
    fun key(m: YearMonth): Int = m.year * 12 + (m.monthValue - 1)
    fun fromKey(k: Int): YearMonth = YearMonth.of(Math.floorDiv(k, 12), Math.floorMod(k, 12) + 1)
}
