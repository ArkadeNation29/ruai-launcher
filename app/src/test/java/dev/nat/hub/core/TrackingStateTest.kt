package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingStateTest {
    @Test fun statusDariDuaBendera() {
        assertEquals(Tracking.TRACKED, TrackingState.of(removed = false, ignored = false))
        assertEquals(Tracking.IGNORED, TrackingState.of(removed = false, ignored = true))
        assertEquals(Tracking.REMOVED, TrackingState.of(removed = true, ignored = false))
        assertEquals(Tracking.REMOVED, TrackingState.of(removed = true, ignored = true))   // dikeluarkan mengalahkan diabaikan
    }

    @Test fun hanyaYangDilacakMerekamDanMasukStatistik() {
        assertTrue(TrackingState.records(Tracking.TRACKED) && TrackingState.inStats(Tracking.TRACKED))
        assertFalse(TrackingState.records(Tracking.IGNORED) || TrackingState.inStats(Tracking.IGNORED))
        assertFalse(TrackingState.records(Tracking.REMOVED) || TrackingState.inStats(Tracking.REMOVED))
    }

    @Test fun diabaikanTetapTerdaftarDikeluarkanTidak() {
        assertTrue(TrackingState.listed(Tracking.TRACKED) && TrackingState.listed(Tracking.IGNORED))
        assertFalse(TrackingState.listed(Tracking.REMOVED))
    }

    @Test fun disembunyikanHanyaMemengaruhiHomeBukanPelacakan() {
        for (t in listOf(Tracking.TRACKED, Tracking.IGNORED)) {
            assertTrue(TrackingState.onHome(t, concealed = false))
            assertFalse(TrackingState.onHome(t, concealed = true))
        }
        assertFalse(TrackingState.onHome(Tracking.REMOVED, concealed = false))
        // dilacak + disembunyikan: tetap merekam dan masuk statistik
        assertTrue(TrackingState.records(Tracking.TRACKED) && TrackingState.inStats(Tracking.TRACKED))
    }
}
