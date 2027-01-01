package dev.nat.hub.core

/** D5 — daftar game pada satu hari: waktu per game = jumlah semua time id (varian); hanya > 0, terpanjang dulu (seri: id). */
object DayList {
    fun of(games: List<GameTimes>, dayByTimeId: Map<String, Long>): List<Pair<String, Long>> =
        games.map { g -> g.id to g.timeIds.sumOf { dayByTimeId[it] ?: 0L } }
            .filter { it.second > 0L }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
}
