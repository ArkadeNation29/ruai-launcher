package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Test

class RankLogicTest {
    private fun r(id: String, min: Long, last: Long = 0L, extraMs: Long = 0L) =
        RankInput(id, min * 60_000L + extraMs, last)

    @Test fun nolGame() {
        assertEquals(emptyList<RankInput>(), RankLogic.top(emptyList()))
    }

    @Test fun ambangSatuMenit() {
        val out = RankLogic.top(listOf(RankInput("a", 59_999L, 1), RankInput("b", 60_000L, 1)))
        assertEquals(listOf("b"), out.map { it.id })
    }

    @Test fun satuSampaiTigaTanpaLubang() {
        val out = RankLogic.top(listOf(r("a", 10), r("b", 30), r("c", 20)))
        assertEquals(listOf("b", "c", "a"), out.map { it.id })
    }

    @Test fun maksimalEmpat() {
        val out = RankLogic.top((1..9).map { r("g$it", it.toLong() * 10) })
        assertEquals(listOf("g9", "g8", "g7", "g6"), out.map { it.id })
    }

    @Test fun seriTerakhirDimainkanMenang() {
        val out = RankLogic.top(listOf(r("lama", 50, last = 100), r("baru", 50, last = 900), r("atas", 80, last = 1)))
        assertEquals(listOf("atas", "baru", "lama"), out.map { it.id })
    }

    @Test fun seriMenurutSatuanMenitYangTampil() {
        // 50m00s vs 50m45s: tampil sama (50m) -> seri -> yang terakhir dimainkan menang
        val a = RankInput("a", 50 * 60_000L + 45_000L, lastPlayedMs = 100)
        val b = RankInput("b", 50 * 60_000L, lastPlayedMs = 900)
        assertEquals(listOf("b", "a"), RankLogic.top(listOf(a, b)).map { it.id })
        // granularitas 1 ms = perbandingan persis
        assertEquals(listOf("a", "b"), RankLogic.top(listOf(a, b), granularityMs = 1).map { it.id })
    }

    @Test fun seriTotalUrutIdDeterministik() {
        val x = RankInput("x", 120_000L, 5)
        val y = RankInput("y", 120_000L, 5)
        assertEquals(listOf("x", "y"), RankLogic.top(listOf(y, x)).map { it.id })
    }
}
