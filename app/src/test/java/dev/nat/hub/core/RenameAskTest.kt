package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RenameAskTest {
    private fun v(id: String, size: Long = 100, head: String = "h") = VariantRef(id, "e:$id", Fp(size, 1, head))
    private val yes: (String, String) -> Boolean = { _, _ -> true }
    private fun ask(old: String, vararg c: String) = RenameAsk(old, "e:$old", "T $old", c.map { AskCandidate(it, "e:$it", "T $it") })

    @Test fun duaKandidatDitanya() {
        val r = RenameAsks.find(listOf(v("a")), listOf(v("b"), v("c")), emptyMap(), yes)
        assertEquals(listOf("b", "c"), r.single().candidates.map { it.id })
    }

    @Test fun satuLawanSatuTidakDitanya() {
        assertTrue(RenameAsks.find(listOf(v("a")), listOf(v("b")), emptyMap(), yes).isEmpty())
    }

    @Test fun dariDuaHilangSatuKandidatDitanyaDuaDuanya() {
        assertEquals(2, RenameAsks.find(listOf(v("a"), v("b")), listOf(v("c")), emptyMap(), yes).size)
    }

    @Test fun tanpaDataAtauTanpaKemiripanTidakDitanya() {
        assertTrue(RenameAsks.find(listOf(v("a")), listOf(v("b"), v("c")), emptyMap()) { _, _ -> false }.isEmpty())
        assertTrue(RenameAsks.find(listOf(v("a")), listOf(v("b", 5), v("c", 6)), emptyMap(), yes).isEmpty())
    }

    @Test fun pruneMembuangYangBasi() {
        val asks = listOf(ask("a", "b", "c"))
        assertEquals(listOf("c"), RenameAsks.prune(asks, setOf("c"), yes).single().candidates.map { it.id })
        assertTrue(RenameAsks.prune(asks, setOf("a", "b"), yes).isEmpty())
        assertTrue(RenameAsks.prune(asks, emptySet(), yes).isEmpty())
        assertTrue(RenameAsks.prune(asks, setOf("b")) { _, _ -> false }.isEmpty())
    }

    @Test fun resolveMembuangKandidatTerpakai() {
        val asks = listOf(ask("a", "c", "d"), ask("b", "c", "d"))
        assertEquals(listOf("d"), RenameAsks.resolve(asks, "a", "c").single().candidates.map { it.id })
        assertEquals(2, RenameAsks.resolve(asks, "a", null).single().candidates.size)
    }

    @Test fun planEntriHanyaBilaLamaHilang() {
        val a = ask("a", "c")
        assertEquals(mapOf("e:a" to "e:c"), RenameAsks.plan(a, a.candidates[0], setOf("e:c")).entryMoves)
        assertTrue(RenameAsks.plan(a, a.candidates[0], setOf("e:a", "e:c")).entryMoves.isEmpty())
    }

    @Test fun hasDataMengenaliRiwayatDanStatus() {
        assertTrue(RenameAsks.hasData(mapOf("d:20000:a" to 5L), "a", "e"))
        assertTrue(RenameAsks.hasData(mapOf("ig" to setOf("e")), "a", "e"))
        assertFalse(RenameAsks.hasData(mapOf("t:b" to 5L, "d:20000:b" to 5L), "a", "e"))
    }

    @Test fun codecBolakBalik() {
        val asks = listOf(ask("emu:x:a|b", "c", "d"), ask("z", "c"))
        assertEquals(asks, RenameAsks.decode(RenameAsks.encode(asks)))
        assertTrue(RenameAsks.decode("").isEmpty())
    }
}
