package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DayListTest {
    private val min = 60_000L

    @Test fun varianDijumlahkanDanUrutTerpanjang() {
        val g = listOf(GameTimes("j2me:a", listOf("j2me:a|v1", "j2me:a|v2"), 0L), GameTimes("app:b", listOf("app:b"), 0L))
        val r = DayList.of(g, mapOf("j2me:a|v1" to 10 * min, "j2me:a|v2" to 5 * min, "app:b" to 20 * min))
        assertEquals(listOf("app:b" to 20 * min, "j2me:a" to 15 * min), r)
    }

    @Test fun nolDanTidakAdaDataDiabaikan() {
        val g = listOf(GameTimes("app:a", listOf("app:a"), 0L), GameTimes("app:b", listOf("app:b"), 0L))
        assertEquals(listOf("app:b" to 1L), DayList.of(g, mapOf("app:a" to 0L, "app:b" to 1L)))
        assertTrue(DayList.of(g, emptyMap()).isEmpty())
    }

    @Test fun seriUrutIdSupayaStabil() {
        val g = listOf(GameTimes("app:z", listOf("app:z"), 0L), GameTimes("app:a", listOf("app:a"), 0L))
        assertEquals(listOf("app:a", "app:z"), DayList.of(g, mapOf("app:z" to min, "app:a" to min)).map { it.first })
    }
}
