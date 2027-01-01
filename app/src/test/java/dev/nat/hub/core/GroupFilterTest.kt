package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupFilterTest {
    private fun g(id: String, p: String?, st: Status = Status.ONGOING, vararg tags: String) =
        GameFacts(id, p, tags.toSet(), st)

    private val games = listOf(
        g("zelda", "NES", Status.FINISHED, "rpg"),
        g("tetris", "GB", Status.ONGOING, "puzzle"),
        g("mario", "NES", Status.NOT_PLAYED, "platformer"),
        g("ml", "Android", Status.ONGOING, "moba"),
        g("lain", null, Status.NOT_PLAYED),
    )
    private val order = listOf("NES", "GB", "Android")

    @Test fun tanpaFilterDaftarDatar() {
        val r = GroupFilter.apply(games, Selection(), order)
        assertFalse(r.grouped)
        assertEquals(listOf("zelda", "tetris", "mario", "ml", "lain"), r.groups.single().ids)
    }

    @Test fun tagUmumMenyaringDatarGabunganAtau() {
        val r = GroupFilter.apply(games, Selection(tags = setOf("rpg", "moba")), order)
        assertFalse(r.grouped)
        assertEquals(listOf("zelda", "ml"), r.groups.single().ids)
    }

    @Test fun statusSebagaiTag() {
        val r = GroupFilter.apply(games, Selection(tags = setOf(Status.FINISHED.key, Status.NOT_PLAYED.key)), order)
        assertEquals(listOf("zelda", "mario", "lain"), r.groups.single().ids)
    }

    @Test fun platformTerpilihSatuGrupPerPlatformUrutanKanonik() {
        val r = GroupFilter.apply(games, Selection(platforms = setOf("Android", "NES")), order)
        assertTrue(r.grouped)
        assertEquals(listOf("NES", "Android"), r.groups.map { it.platform })
        assertEquals(listOf("zelda", "mario"), r.groups[0].ids)
        assertEquals(listOf("ml"), r.groups[1].ids)
    }

    @Test fun platformDipadukanDenganTag() {
        val r = GroupFilter.apply(games, Selection(platforms = setOf("NES"), tags = setOf("rpg")), order)
        assertEquals(listOf("zelda"), r.groups.single().ids)
    }

    @Test fun grupKosongDibuang() {
        val r = GroupFilter.apply(games, Selection(platforms = setOf("NES", "GB"), tags = setOf("puzzle")), order)
        assertEquals(listOf("GB"), r.groups.map { it.platform })
    }

    @Test fun belumDitagDiAkhir() {
        val r = GroupFilter.apply(games, Selection(platforms = setOf("GB"), includeUntagged = true), order)
        assertEquals(listOf("GB", null), r.groups.map { it.platform })
        assertEquals(listOf("lain"), r.groups.last().ids)
    }

    @Test fun platformTakDikenalDiAkhirSebelumBelumDitag() {
        val extra = games + g("x", "Zzz")
        val r = GroupFilter.apply(extra, Selection(platforms = setOf("Zzz", "GB"), includeUntagged = true), order)
        assertEquals(listOf("GB", "Zzz", null), r.groups.map { it.platform })
    }

    @Test fun satuGameHanyaDiSatuGrup() {
        val r = GroupFilter.apply(games, Selection(platforms = setOf("NES", "GB", "Android"), includeUntagged = true), order)
        val ids = r.groups.flatMap { it.ids }
        assertEquals(games.size, ids.size)
        assertEquals(games.size, ids.toSet().size)
    }

    @Test fun hasilKosong() {
        assertTrue(GroupFilter.apply(emptyList(), Selection(), order).groups.isEmpty())
        assertTrue(GroupFilter.apply(games, Selection(tags = setOf("nope")), order).groups.isEmpty())
    }
}
