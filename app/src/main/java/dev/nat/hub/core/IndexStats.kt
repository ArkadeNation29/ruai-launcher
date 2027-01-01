package dev.nat.hub.core

/** Satu baris Index Games. [platform] null tidak pernah muncul di sini (belum ditag masuk ke [IndexStats.other]). */
data class PlatformRow(val platform: String, val count: Int)

/** Ringkasan koleksi: [total] semua game, [rows] platform terbanyak, [other] sisanya (platform lain + belum ditag). */
data class IndexStats(val total: Int, val rows: List<PlatformRow>, val other: Int)

/** Hitungan status untuk kartu Progression. */
data class Progress(val finished: Int, val ongoing: Int, val notPlayed: Int)

/** Dashboard — kartu Index Games dan Progression (mock): tidak bergantung bulan, memakai seluruh koleksi yang terlihat. */
object IndexLogic {
    /** [platforms] = platform tiap game (null = belum ditag). Baris: [topN] platform terbanyak (seri: nama), sisanya ke [IndexStats.other]. */
    fun of(platforms: List<String?>, topN: Int = 3): IndexStats {
        val rows = platforms.filterNotNull().groupingBy { it }.eachCount()
            .map { PlatformRow(it.key, it.value) }
            .sortedWith(compareByDescending<PlatformRow> { it.count }.thenBy { it.platform })
            .take(topN.coerceAtLeast(0))
        return IndexStats(platforms.size, rows, platforms.size - rows.sumOf { it.count })
    }
}

object ProgressLogic {
    fun of(statuses: List<Status>): Progress = Progress(
        finished = statuses.count { it == Status.FINISHED },
        ongoing = statuses.count { it == Status.ONGOING },
        notPlayed = statuses.count { it == Status.NOT_PLAYED },
    )
}
