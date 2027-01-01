package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanPolicyTest {
    private val min = 60_000L

    @Test fun belumPernahDipindaiAtauManualSelalu() {
        assertTrue(ScanPolicy.shouldScanStorage(null, 1_000L, false))
        assertTrue(ScanPolicy.shouldScanStorage(1_000L, 2_000L, true))
    }

    @Test fun dalamIntervalTidakDipindai() {
        val t0 = 10_000_000L
        assertFalse(ScanPolicy.shouldScanStorage(t0, t0 + 1 * min, false))
        assertFalse(ScanPolicy.shouldScanStorage(t0, t0 + 29 * min, false))
    }

    @Test fun lewatIntervalDipindai() {
        val t0 = 10_000_000L
        assertTrue(ScanPolicy.shouldScanStorage(t0, t0 + 30 * min, false))
        assertTrue(ScanPolicy.shouldScanStorage(t0, t0 + 300 * min, false))
    }

    @Test fun jamMundurDipindaiDemiKeamanan() {
        assertTrue(ScanPolicy.shouldScanStorage(10_000_000L, 5_000_000L, false))
    }

    @Test fun cekUlangPelacakBilaSesiTerbuka() {
        assertTrue(ScanPolicy.shouldRecheckTracker(1, 0L, 1_000_000L))
    }

    @Test fun cekUlangPelacakBilaBaruMeluncurkanGame() {
        val now = 100 * min
        assertTrue(ScanPolicy.shouldRecheckTracker(0, now - 2 * min, now))
        assertTrue(ScanPolicy.shouldRecheckTracker(0, now - 10 * min, now))
    }

    @Test fun tidakCekUlangBilaTidakAdaAlasan() {
        val now = 100 * min
        assertFalse(ScanPolicy.shouldRecheckTracker(0, 0L, now))             // tidak pernah meluncurkan
        assertFalse(ScanPolicy.shouldRecheckTracker(0, now - 11 * min, now)) // sudah lama
        assertFalse(ScanPolicy.shouldRecheckTracker(0, now + 5 * min, now))  // jam mundur
    }

    @Test fun jedaCekUlangPendekDanTotalWajar() {
        val d = ScanPolicy.TRACKER_DELAYS_MS
        assertTrue(d.all { it in 500L..10_000L })
        assertTrue(d.sum() <= 15_000L)
        assertEquals(3, d.size)
    }
}
