package dev.nat.hub.core

import java.time.LocalDate

enum class BarKind { OUTSIDE, FUTURE, EMPTY, ACTIVE }

/** Satu batang Overview. [fraction] 0..1 relatif terhadap hari terpanjang minggu itu (hanya untuk ACTIVE). */
data class Bar(val date: LocalDate, val ms: Long, val kind: BarKind, val fraction: Float, val isToday: Boolean) {
    /** Hari yang bisa diketuk untuk melihat daftar game (D5): hari di bulan yang sudah/sedang berjalan. */
    val selectable: Boolean get() = kind == BarKind.EMPTY || kind == BarKind.ACTIVE
}

/**
 * D5 — batang Overview untuk satu minggu: hari di luar bulan diredupkan dan tidak dihitung (OUTSIDE),
 * hari mendatang berupa pil datar (FUTURE), hari lalu tanpa data berupa titik (EMPTY), sisanya batang (ACTIVE).
 */
object WeekBars {
    fun of(week: Week, dailyMs: Map<LocalDate, Long>, today: LocalDate): List<Bar> {
        val max = week.days.filter { it.inMonth && !it.date.isAfter(today) }.maxOfOrNull { dailyMs[it.date] ?: 0L } ?: 0L
        return week.days.map { c ->
            val kind = when {
                !c.inMonth -> BarKind.OUTSIDE
                c.date.isAfter(today) -> BarKind.FUTURE
                (dailyMs[c.date] ?: 0L) > 0L -> BarKind.ACTIVE
                else -> BarKind.EMPTY
            }
            val ms = if (kind == BarKind.ACTIVE) dailyMs[c.date] ?: 0L else 0L
            val fraction = if (kind == BarKind.ACTIVE && max > 0L) (ms.toFloat() / max).coerceIn(0f, 1f) else 0f
            Bar(c.date, ms, kind, fraction, c.date == today)
        }
    }
}
