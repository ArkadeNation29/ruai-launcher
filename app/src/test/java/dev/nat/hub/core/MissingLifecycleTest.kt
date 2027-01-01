package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MissingLifecycleTest {
    private val day = 86_400_000L
    private val hour = 3_600_000L
    private fun missing(s: MissingState, t: Long) = MissingLifecycle.onScan(s, t, healthy = true, present = false)

    @Test fun sehatHanyaBilaSemuaTerpenuhi() {
        assertTrue(MissingLifecycle.isHealthy(true, true, true))
        assertFalse(MissingLifecycle.isHealthy(false, true, true))
        assertFalse(MissingLifecycle.isHealthy(true, false, true))
        assertFalse(MissingLifecycle.isHealthy(true, true, false))
    }

    @Test fun peringatanSetelah14HariSehat() {
        var o = missing(MissingState(), 0)
        assertEquals(MissingAction.NONE, o.action)
        o = missing(o.state, 13 * day)
        assertEquals(MissingAction.NONE, o.action)
        o = missing(o.state, 14 * day)
        assertEquals(MissingAction.SHOW_WARNING, o.action)
        o = missing(o.state, 15 * day) // peringatan belum terlihat: tidak ada penghapusan
        assertEquals(MissingAction.NONE, o.action)
    }

    @Test fun hapusPalingCepat24JamSetelahPeringatanTerlihat() {
        var o = missing(MissingState(), 0)
        o = missing(o.state, 14 * day)
        var s = MissingLifecycle.markWarningSeen(o.state, 20 * day)
        s = MissingLifecycle.markWarningSeen(s, 25 * day) // kedua kali diabaikan
        assertEquals(20 * day, s.warningSeenAtMs)
        o = missing(s, 20 * day + 23 * hour)
        assertEquals(MissingAction.NONE, o.action)
        o = missing(o.state, 20 * day + 24 * hour)
        assertEquals(MissingAction.DELETE_TRACKING, o.action)
    }

    @Test fun terlihatSebelumPeringatanDiabaikan() {
        val s = MissingLifecycle.markWarningSeen(MissingState(), 5 * day)
        assertEquals(null, s.warningSeenAtMs)
    }

    @Test fun izinDicabutTidakMemicuPenghapusan() {
        var o = missing(MissingState(), 0)
        o = missing(o.state, 14 * day)
        val seen = MissingLifecycle.markWarningSeen(o.state, 15 * day)
        // izin dicabut / penyimpanan tak terpasang / hasil kosong -> scan tidak sehat
        val u = MissingLifecycle.onScan(seen, 40 * day, healthy = false, present = false)
        assertEquals(MissingAction.NONE, u.action)
        assertEquals(seen.copy(lastCheckMs = null), u.state)
    }

    @Test fun jedaTidakSehatTidakDihitung() {
        var o = missing(MissingState(), 0)
        o = MissingLifecycle.onScan(o.state, 10 * day, healthy = false, present = false)
        o = missing(o.state, 20 * day)
        assertEquals(0L, o.state.missingHealthyMs)
        assertEquals(MissingAction.NONE, o.action)
    }

    @Test fun gameKembaliMembatalkanSemua() {
        var o = missing(MissingState(), 0)
        o = missing(o.state, 14 * day)
        val seen = MissingLifecycle.markWarningSeen(o.state, 15 * day)
        o = MissingLifecycle.onScan(seen, 16 * day, healthy = true, present = true)
        assertEquals(MissingState(), o.state)
        assertEquals(MissingAction.NONE, o.action)
        // hilang lagi: mulai dari nol
        o = missing(o.state, 17 * day)
        o = missing(o.state, 30 * day)
        assertEquals(MissingAction.NONE, o.action)
    }

    @Test fun jamMundurTidakMengurangiHitungan() {
        var o = missing(MissingState(), 10 * day)
        o = missing(o.state, 5 * day)
        assertEquals(0L, o.state.missingHealthyMs)
    }

    @Test fun adaDiScanTidakSehatTidakMembatalkan() {
        var o = missing(MissingState(), 0)
        o = missing(o.state, 14 * day)
        val u = MissingLifecycle.onScan(o.state, 15 * day, healthy = false, present = true)
        assertTrue(u.state.warned)
    }
}
