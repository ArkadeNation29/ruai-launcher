package dev.nat.hub.core

import java.time.Instant
import java.time.ZoneId

/** Satu kejadian main. [atMs] = waktu terakhir dimainkan (akhir sesi). Hanya yang dibuka lewat Hub. */
data class PlayEvent(val entryId: String, val variantId: String, val atMs: Long)

/** H2 — kartu "Play Again?". Pergantian hari jam 04:00 (khusus kartu ini; statistik tetap 00:00, S5). */
object HeroLogic {
    const val DAY_START_HOUR = 4

    /** Awal "hari" Play Again? yang memuat [nowMs]: 04:00 terakhir yang <= now. */
    fun dayStartMs(nowMs: Long, zone: ZoneId): Long {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val todayStart = today.atTime(DAY_START_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
        if (todayStart <= nowMs) return todayStart
        return today.minusDays(1).atTime(DAY_START_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
    }

    /**
     * Event terakhir dalam "hari" ini (hanya versi terakhir), atau null.
     * Dibuang: event di masa depan (jam diubah mundur), game tersembunyi, game yang sudah tidak ada.
     * Sesi dihitung menurut waktu akhirnya: sesi 23:50–03:50 milik hari sebelumnya, sesi 03:30–04:20 milik hari ini.
     */
    fun pick(
        events: List<PlayEvent>,
        nowMs: Long,
        zone: ZoneId,
        hiddenEntries: Set<String>,
        existingEntries: Set<String>,
    ): PlayEvent? {
        val from = dayStartMs(nowMs, zone)
        return events
            .filter { it.atMs in from..nowMs && it.entryId !in hiddenEntries && it.entryId in existingEntries }
            .maxWithOrNull(compareBy<PlayEvent> { it.atMs }.thenBy { it.variantId })
    }
}
