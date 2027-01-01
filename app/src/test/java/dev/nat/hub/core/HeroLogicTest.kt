package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class HeroLogicTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private fun ms(d: Int, h: Int, m: Int = 0): Long =
        LocalDateTime.of(2026, 10, d, h, m).atZone(zone).toInstant().toEpochMilli()

    private val all = setOf("a", "b", "c")
    private fun pick(events: List<PlayEvent>, now: Long, hidden: Set<String> = emptySet(), exist: Set<String> = all) =
        HeroLogic.pick(events, now, zone, hidden, exist)

    @Test fun belumAdaRiwayat() {
        assertNull(pick(emptyList(), ms(20, 10)))
    }

    @Test fun batasHariJam0400() {
        assertEquals(ms(20, 4), HeroLogic.dayStartMs(ms(20, 4), zone))
        assertEquals(ms(20, 4), HeroLogic.dayStartMs(ms(20, 23, 59), zone))
        assertEquals(ms(19, 4), HeroLogic.dayStartMs(ms(20, 3, 59), zone))
        assertEquals(ms(19, 4), HeroLogic.dayStartMs(ms(20, 0, 0), zone))
    }

    @Test fun mainTadiMalamSebelum0400BukanHariIni() {
        val e = PlayEvent("a", "a1", ms(19, 23, 50))
        assertNull(pick(listOf(e), ms(20, 10)))
    }

    @Test fun sesiLewat0400MilikHariBaruMenurutAkhirSesi() {
        // sesi 03:30-04:20, terakhir dimainkan 04:20
        val e = PlayEvent("a", "a1", ms(20, 4, 20))
        assertEquals(e, pick(listOf(e), ms(20, 10)))
        // sesi 23:00-03:50 berakhir sebelum 04:00 -> hari lalu
        val f = PlayEvent("a", "a1", ms(20, 3, 50))
        assertNull(pick(listOf(f), ms(20, 10)))
    }

    @Test fun masihHariLaluSampai0400() {
        val e = PlayEvent("a", "a1", ms(19, 22))
        assertEquals(e, pick(listOf(e), ms(20, 3, 30))) // jam 03:30 masih "kemarin"
        assertNull(pick(listOf(e), ms(20, 4, 1)))
    }

    @Test fun hanyaVersiTerakhir() {
        val v1 = PlayEvent("a", "a-v1", ms(20, 8))
        val v2 = PlayEvent("a", "a-v2", ms(20, 9))
        val other = PlayEvent("b", "b1", ms(20, 7))
        assertEquals(v2, pick(listOf(v1, other, v2), ms(20, 12)))
    }

    @Test fun jamDiubahMundurAbaikanEventMasaDepan() {
        val future = PlayEvent("a", "a1", ms(20, 15))
        val past = PlayEvent("b", "b1", ms(20, 9))
        assertEquals(past, pick(listOf(future, past), ms(20, 12)))
        assertNull(pick(listOf(future), ms(20, 12)))
    }

    @Test fun jamDiubahMajuTidakMenampilkanKemarin() {
        val e = PlayEvent("a", "a1", ms(20, 9))
        assertNull(pick(listOf(e), ms(21, 5)))
    }

    @Test fun tersembunyiDanDihapusDikecualikan() {
        val a = PlayEvent("a", "a1", ms(20, 9))
        val b = PlayEvent("b", "b1", ms(20, 8))
        assertEquals(b, pick(listOf(a, b), ms(20, 12), hidden = setOf("a")))
        assertEquals(b, pick(listOf(a, b), ms(20, 12), exist = setOf("b")))
        assertNull(pick(listOf(a, b), ms(20, 12), hidden = setOf("a", "b")))
    }
}
