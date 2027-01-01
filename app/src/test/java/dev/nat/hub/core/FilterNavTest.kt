package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FilterNavTest {
    @Test fun hitungPilihan() {
        assertEquals(0, FilterNav.count(Selection()))
        assertEquals(4, FilterNav.count(Selection(setOf("NES", "GB"), true, setOf("rpg"))))
    }

    @Test fun opsiUrutanSemuaPlatformBelumDitag() {
        val o = FilterNav.options(listOf("NES", "GB"), true)
        assertEquals(listOf(Selection(), Selection(platforms = setOf("NES")), Selection(platforms = setOf("GB")), Selection(includeUntagged = true)), o)
        assertEquals(listOf(Selection()), FilterNav.options(emptyList(), false))
    }

    @Test fun majuDanMundurMelingkar() {
        val o = FilterNav.options(listOf("NES", "GB"), false)
        assertEquals(o[1], FilterNav.step(o, o[0], true))
        assertEquals(o[0], FilterNav.step(o, o[2], true))   // maju dari terakhir kembali ke Semua
        assertEquals(o[2], FilterNav.step(o, o[0], false))  // mundur dari Semua ke terakhir
        assertEquals(o[0], FilterNav.step(o, o[1], false))
    }

    @Test fun pilihanTidakDikenalMajuKeSemuaMundurKeTerakhir() {
        val o = FilterNav.options(listOf("NES", "GB"), true)
        val multi = Selection(platforms = setOf("NES", "GB"))
        assertEquals(o.first(), FilterNav.step(o, multi, true))
        assertEquals(o.last(), FilterNav.step(o, multi, false))
    }

    @Test fun opsiKosongTidakMengubah() {
        val s = Selection(tags = setOf("x"))
        assertEquals(s, FilterNav.step(emptyList(), s, true))
    }

    @Test fun sanitizeMembuangYangSudahTidakAda() {
        val sel = Selection(setOf("NES", "GBA"), true, setOf("rpg", "status:finished"))
        val r = FilterNav.sanitize(sel, setOf("NES"), setOf("rpg"), false)
        assertEquals(Selection(setOf("NES"), false, setOf("rpg")), r)
    }

    @Test fun sanitizeTanpaPerubahanMengembalikanObjekSama() {
        val sel = Selection(setOf("NES"), true, setOf("rpg"))
        assertSame(sel, FilterNav.sanitize(sel, setOf("NES", "GB"), setOf("rpg", "puzzle"), true))
    }
}
