package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Test

class InitialsTest {
    @Test fun spesifikasiH5() {
        assertEquals("ML", Initials.of("Mobile Legends: Bang Bang"))
        assertEquals("ML", Initials.of("MLBB"))
        assertEquals("PT", Initials.of("Pathos"))
        assertEquals("LM", Initials.of("Lumi Master"))
        assertEquals("DM", Initials.of("Dr. Mario"))
        assertEquals("KF", Initials.of("King of Fighters"))
        assertEquals("TT", Initials.of("Tetris"))
        assertEquals("AO", Initials.of("Aoe"))
    }

    @Test fun kataSambungDilewati() {
        assertEquals("KF", Initials.of("King of the Fighters"))
        assertEquals("BS", Initials.of("Bola dan Sepak"))
        assertEquals("WT", Initials.of("The Witcher")) // tersisa 1 kata -> dua konsonan awal
    }

    @Test fun semuaKataSambungTidakDilewati() {
        assertEquals("TH", Initials.of("The"))
        assertEquals("AD", Initials.of("A dan"))
    }

    @Test fun tandaBacaDanApostrof() {
        assertEquals("PM", Initials.of("Pac-Man"))
        assertEquals("KD", Initials.of("Kirby's Dream Land"))
        assertEquals("MB", Initials.of("  mobile   bang  "))
    }

    @Test fun angkaDanKasusPinggir() {
        assertEquals("20", Initials.of("2048"))
        assertEquals("X", Initials.of("X"))
        assertEquals("?", Initials.of(""))
        assertEquals("?", Initials.of(" ... "))
    }
}
