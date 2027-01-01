package dev.nat.hub.core

/** Satu game untuk peringkat: id game, semua time id-nya (varian), dan waktu terakhir dimainkan. */
data class GameTimes(val id: String, val timeIds: List<String>, val lastMs: Long)

/** D3 — peringkat Top 4 untuk satu bulan: waktu per game = jumlah semua time id (varian) pada bulan itu. */
object MonthRank {
    fun top(games: List<GameTimes>, monthTotals: Map<String, Long>): List<RankInput> =
        RankLogic.top(games.map { g -> RankInput(g.id, g.timeIds.sumOf { monthTotals[it] ?: 0L }, g.lastMs) })
}
