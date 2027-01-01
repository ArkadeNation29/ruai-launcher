package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrphanTest {
    private val day = 24L * 60 * 60 * 1000

    @Test fun tenggatLebihPendekDariPeringatanGameHilang() {
        assertEquals(7L * day, OrphanLifecycle.PURGE_AFTER_MS)
        assertTrue(OrphanLifecycle.PURGE_AFTER_MS < MissingLifecycle.WARN_AFTER_MS)
    }

    @Test fun menghitungSelisihAntarScanSehat() {
        var o = OrphanLifecycle.onScan(OrphanState(0L, 0L), 2 * day, healthy = true, present = false)
        assertEquals(OrphanState(2 * day, 2 * day), o.state)
        o = OrphanLifecycle.onScan(o.state!!, 6 * day, healthy = true, present = false)
        assertEquals(OrphanState(6 * day, 6 * day), o.state); assertFalse(o.purge)
        o = OrphanLifecycle.onScan(o.state!!, 8 * day, healthy = true, present = false)
        assertTrue(o.purge); assertNull(o.state)
    }

    @Test fun pasangUlangMembatalkan() {
        val o = OrphanLifecycle.onScan(OrphanState(5 * day, 0L), day, healthy = true, present = true)
        assertTrue(o.state == null && !o.purge)
    }

    @Test fun scanTidakSehatMemutusRantaiTanpaMenghitung() {
        val o = OrphanLifecycle.onScan(OrphanState(3 * day, 10L), 100 * day, healthy = false, present = false)
        assertEquals(OrphanState(3 * day, null), o.state); assertFalse(o.purge)
        // scan sehat berikutnya mulai dari nol selisih, bukan 100 hari
        val n = OrphanLifecycle.onScan(o.state!!, 101 * day, healthy = true, present = false)
        assertEquals(3 * day, n.state!!.missingHealthyMs)
    }

    @Test fun jamMundurDihitungNol() {
        val o = OrphanLifecycle.onScan(OrphanState(2 * day, 10 * day), 5 * day, healthy = true, present = false)
        assertEquals(2 * day, o.state!!.missingHealthyMs)
    }

    @Test fun kodeSimpanBolakBalikDanRusakNull() {
        for (s in listOf(OrphanState(), OrphanState(5L, 7L), OrphanState(0L, null))) assertEquals(s, OrphanCodec.decode(OrphanCodec.encode(s)))
        for (bad in listOf("", "1", "x|1", "-1|2", "1|abc", "1|2|3")) assertTrue("'$bad'", OrphanCodec.decode(bad) == null)
    }

    @Test fun namaCadangan() {
        assertEquals("com.x.y", MissingNames.fallback("app:com.x.y"))
        assertEquals("tetris", MissingNames.fallback("j2me:tetris"))
        assertEquals("contra", MissingNames.fallback("emu:nes:contra"))
        assertEquals("lain", MissingNames.fallback("lain"))
        assertEquals("app:", MissingNames.fallback("app:"))
    }
}
