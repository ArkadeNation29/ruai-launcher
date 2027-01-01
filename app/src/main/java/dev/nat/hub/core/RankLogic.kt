package dev.nat.hub.core

data class RankInput(val id: String, val totalMs: Long, val lastPlayedMs: Long)

/** D3 — peringkat podium Top 4. */
object RankLogic {
    const val MIN_MS = 60_000L
    const val TOP_N = 4

    /**
     * Ambang minimal 1 menit. Urut waktu menurun; seri = yang terakhir dimainkan menang.
     * Perbandingan memakai [granularityMs] (default 1 menit = satuan yang tampil di pill),
     * jadi dua game yang tampil sama dianggap seri. Pakai 1 untuk perbandingan milidetik persis.
     * Seri total (waktu dan terakhir main sama): urut id supaya deterministik.
     */
    fun top(inputs: List<RankInput>, n: Int = TOP_N, granularityMs: Long = 60_000L): List<RankInput> {
        val g = granularityMs.coerceAtLeast(1L)
        return inputs
            .filter { it.totalMs >= MIN_MS }
            .sortedWith(
                compareByDescending<RankInput> { it.totalMs / g }
                    .thenByDescending { it.lastPlayedMs }
                    .thenBy { it.id },
            )
            .take(n)
    }
}
