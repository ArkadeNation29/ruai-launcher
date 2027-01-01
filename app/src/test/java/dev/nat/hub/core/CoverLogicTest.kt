package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CoverLogicTest {
    private fun item(id: String, has: Boolean = false, st: CoverRowState? = null, title: String = id) = CoverItem(id, title, has, st)

    @Test fun yangBelumPunyaCoverDiAtas() {
        val l = listOf(item("b", has = true), item("a", has = true), item("z"), item("m"))
        assertEquals(listOf("m", "z", "a", "b"), CoverLogic.apply(l, CoverFilter.ALL, "").map { it.id })
    }

    @Test fun saringanBelumAdaDanTidakDitemukan() {
        val l = listOf(item("a", has = true), item("b"), item("c", st = CoverRowState.NOT_FOUND), item("d", st = CoverRowState.FOUND, has = true))
        assertEquals(listOf("b", "c"), CoverLogic.apply(l, CoverFilter.MISSING, "").map { it.id })
        assertEquals(listOf("c"), CoverLogic.apply(l, CoverFilter.NOT_FOUND, "").map { it.id })
    }

    @Test fun pencarianJudulTanpaPeduliHuruf() {
        val l = listOf(item("1", title = "Hydro Thunder"), item("2", title = "Battletoads"))
        assertEquals(listOf("1"), CoverLogic.apply(l, CoverFilter.ALL, " hydro ").map { it.id })
    }

    @Test fun hitunganPerSaringan() {
        val l = listOf(item("a", has = true), item("b"), item("c", st = CoverRowState.NOT_FOUND))
        val c = CoverLogic.counts(l)
        assertEquals(3, c[CoverFilter.ALL]); assertEquals(2, c[CoverFilter.MISSING]); assertEquals(1, c[CoverFilter.NOT_FOUND])
    }

    @Test fun yangDiunduhHanyaYangBelumPunyaCover() {
        val l = listOf(item("a", has = true), item("b"), item("c", st = CoverRowState.NOT_FOUND))
        assertEquals(listOf("b", "c"), CoverLogic.todo(l).map { it.id })
    }

    @Test fun ringkasan() {
        val l = listOf(item("a", st = CoverRowState.FOUND), item("b", st = CoverRowState.FOUND), item("c", st = CoverRowState.NOT_FOUND), item("d"))
        assertEquals(2 to 1, CoverLogic.summary(l))
    }
}
