package dev.nat.hub.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultRulesTest {
    @Test fun gameRahasiaTidakMasukDashboardWalauDilacak() {
        assertTrue(TrackingState.records(Tracking.TRACKED))   // tetap dicatat
        assertFalse(TrackingState.inDashboard(Tracking.TRACKED, concealed = true))
        assertTrue(TrackingState.inDashboard(Tracking.TRACKED, concealed = false))
    }

    @Test fun diabaikanAtauDikeluarkanTidakMasukDashboard() {
        assertFalse(TrackingState.inDashboard(Tracking.IGNORED, false))
        assertFalse(TrackingState.inDashboard(Tracking.REMOVED, false))
    }

    @Test fun gameRahasiaHanyaDiBrankasBukanDiHome() {
        assertFalse(TrackingState.onHome(Tracking.TRACKED, concealed = true))
        assertTrue(TrackingState.inVault(Tracking.TRACKED, concealed = true))
        assertTrue(TrackingState.inVault(Tracking.IGNORED, concealed = true))   // diabaikan tetap terdaftar
    }

    @Test fun gameBiasaTidakDiBrankas() {
        assertFalse(TrackingState.inVault(Tracking.TRACKED, concealed = false))
    }

    @Test fun gameRahasiaYangDikeluarkanTidakAdaDiBrankas() {
        assertFalse(TrackingState.inVault(Tracking.REMOVED, concealed = true))
    }
}
