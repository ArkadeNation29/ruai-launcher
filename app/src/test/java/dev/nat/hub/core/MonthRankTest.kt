package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthRankTest {
    private val min = 60_000L

    @Test fun varianDijumlahkanPerGame() {
        val g = listOf(GameTimes("j2me:a", listOf("j2me:a|v1", "j2me:a|v2"), 10L), GameTimes("app:b", listOf("app:b"), 5L))
        val r = MonthRank.top(g, mapOf("j2me:a|v1" to 20 * min, "j2me:a|v2" to 15 * min, "app:b" to 30 * min))
        assertEquals(listOf("j2me:a", "app:b"), r.map { it.id })
        assertEquals(35 * min, r[0].totalMs)
    }

    @Test fun dibawahSatuMenitTidakMasukDanKosongKosong() {
        val g = listOf(GameTimes("app:a", listOf("app:a"), 1L))
        assertTrue(MonthRank.top(g, mapOf("app:a" to 59_000L)).isEmpty())
        assertTrue(MonthRank.top(emptyList(), emptyMap()).isEmpty())
    }

    @Test fun seriDimenangkanYangTerakhirDimainkan() {
        val g = listOf(GameTimes("app:a", listOf("app:a"), 100L), GameTimes("app:b", listOf("app:b"), 200L))
        val r = MonthRank.top(g, mapOf("app:a" to 10 * min, "app:b" to 10 * min))
        assertEquals(listOf("app:b", "app:a"), r.map { it.id })
    }

    @Test fun maksimalEmpatPeringkat() {
        val g = (1..6).map { GameTimes("app:$it", listOf("app:$it"), it.toLong()) }
        val r = MonthRank.top(g, (1..6).associate { "app:$it" to it * min })
        assertEquals(listOf("app:6", "app:5", "app:4", "app:3"), r.map { it.id })
    }
}
