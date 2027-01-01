package dev.nat.hub.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HubSessionTest {
    private val open = 1_000_000L

    @Test fun sesiSegeraSetelahDibukaDariHub() {
        assertTrue(HubSession.isHubSession(open, open + 800))
        assertTrue(HubSession.isHubSession(open, open + 5 * 60_000L))
    }

    @Test fun batasAtasSepuluhMenit() {
        assertTrue(HubSession.isHubSession(open, open + 10 * 60_000L))
        assertFalse(HubSession.isHubSession(open, open + 10 * 60_000L + 1))
    }

    @Test fun mulaiSedikitSebelumPenandaMasihDiterimaKarenaSelisihJam() {
        assertTrue(HubSession.isHubSession(open, open - 5_000L))
        assertFalse(HubSession.isHubSession(open, open - 5_001L))
    }

    @Test fun sesiLamaSebelumDibukaDariHubBukanSesiHub() {
        assertFalse(HubSession.isHubSession(open, open - 3_600_000L))
    }

    @Test fun tanpaPenandaPeluncuranBukanSesiHub() {
        assertFalse(HubSession.isHubSession(0L, 12345L))
        assertFalse(HubSession.isHubSession(-1L, 12345L))
    }

    @Test fun gameDibukaLangsungBeberapaHariKemudianBukanSesiHub() {
        assertFalse(HubSession.isHubSession(open, open + 3 * 24 * 3_600_000L))
    }
}
