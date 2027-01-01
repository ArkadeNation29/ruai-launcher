package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexStatsTest {
    @Test fun koleksiKosong() {
        val s = IndexLogic.of(emptyList())
        assertEquals(0, s.total); assertTrue(s.rows.isEmpty()); assertEquals(0, s.other)
    }

    @Test fun tigaPlatformUrutTerbanyak() {
        val p = List(7) { "nes" } + List(5) { "android" } + List(3) { "gb" }
        val s = IndexLogic.of(p)
        assertEquals(15, s.total)
        assertEquals(listOf(PlatformRow("nes", 7), PlatformRow("android", 5), PlatformRow("gb", 3)), s.rows)
        assertEquals(0, s.other)
    }

    @Test fun lebihDariTigaPlatformSisanyaMasukLainnya() {
        val p = List(4) { "a" } + List(3) { "b" } + List(2) { "c" } + listOf("d", "e")
        val s = IndexLogic.of(p)
        assertEquals(listOf("a", "b", "c"), s.rows.map { it.platform })
        assertEquals(2, s.other); assertEquals(11, s.total)
    }

    @Test fun belumDitagMasukLainnyaBukanBaris() {
        val s = IndexLogic.of(listOf("nes", null, null, "nes"))
        assertEquals(listOf(PlatformRow("nes", 2)), s.rows); assertEquals(2, s.other); assertEquals(4, s.total)
    }

    @Test fun seriUrutNamaSupayaStabil() {
        val s = IndexLogic.of(listOf("zz", "aa", "mm"))
        assertEquals(listOf("aa", "mm", "zz"), s.rows.map { it.platform })
    }

    @Test fun totalSamaDenganJumlahBarisDitambahLainnya() {
        val p = listOf("a", "b", "c", "d", null, "a")
        val s = IndexLogic.of(p, topN = 2)
        assertEquals(s.total, s.rows.sumOf { it.count } + s.other)
    }

    @Test fun progresMenghitungTigaStatus() {
        val r = ProgressLogic.of(listOf(Status.ONGOING, Status.NOT_PLAYED, Status.NOT_PLAYED, Status.FINISHED, Status.ONGOING, Status.NOT_PLAYED))
        assertEquals(Progress(1, 2, 3), r)
        assertEquals(Progress(0, 0, 0), ProgressLogic.of(emptyList()))
    }
}
