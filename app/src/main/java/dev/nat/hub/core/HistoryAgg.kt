package dev.nat.hub.core

import java.time.LocalDate
import java.time.YearMonth

/**
 * D4/S5 — agregasi riwayat harian. Masukan = isi mentah prefs: kunci "d:<epochDay>:<timeId>" -> ms.
 * [ids] = time id game yang terlihat (hide/hilang dikecualikan oleh pemanggil). Hanya nilai > 0 dihitung.
 */
object HistoryAgg {
    data class Entry(val day: LocalDate, val id: String, val ms: Long)

    fun parse(key: String, ms: Long): Entry? {
        if (!key.startsWith("d:") || ms <= 0L) return null
        val j = key.indexOf(':', 2)
        if (j < 0) return null
        val day = key.substring(2, j).toLongOrNull() ?: return null
        val id = key.substring(j + 1)
        if (id.isEmpty()) return null
        val date = try { LocalDate.ofEpochDay(day) } catch (e: Exception) { return null }
        return Entry(date, id, ms)
    }

    private fun entries(raw: Map<String, Long>, ids: Set<String>): List<Entry> =
        raw.mapNotNull { (k, v) -> parse(k, v) }.filter { it.id in ids }

    /** Bulan data pertama (null bila belum ada riwayat untuk [ids]). */
    fun firstMonth(raw: Map<String, Long>, ids: Set<String>): YearMonth? =
        entries(raw, ids).minOfOrNull { it.day }?.let { YearMonth.from(it) }

    /** Total per time id pada bulan [month] (tanpa yang 0). */
    fun monthTotals(raw: Map<String, Long>, month: YearMonth, ids: Set<String>): Map<String, Long> {
        val out = HashMap<String, Long>()
        for (e in entries(raw, ids)) if (YearMonth.from(e.day) == month) out[e.id] = (out[e.id] ?: 0L) + e.ms
        return out
    }

    /** Total per hari pada rentang [from]..[to] (inklusif); bahan batang Overview (F2.4). */
    fun dailyTotals(raw: Map<String, Long>, from: LocalDate, to: LocalDate, ids: Set<String>): Map<LocalDate, Long> {
        val out = HashMap<LocalDate, Long>()
        for (e in entries(raw, ids)) if (!e.day.isBefore(from) && !e.day.isAfter(to)) out[e.day] = (out[e.day] ?: 0L) + e.ms
        return out
    }

    /** Total per time id pada satu hari (bahan daftar game harian, D5). */
    fun dayByTimeId(raw: Map<String, Long>, day: LocalDate, ids: Set<String>): Map<String, Long> {
        val out = HashMap<String, Long>()
        for (e in entries(raw, ids)) if (e.day == day) out[e.id] = (out[e.id] ?: 0L) + e.ms
        return out
    }
}
