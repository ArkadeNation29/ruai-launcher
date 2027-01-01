package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastLogicTest {
    private val bgs = listOf(0x0A1519, 0x182125, 0xFFFFFF, 0x000000, 0x808080, 0x65F2FF, 0x5F376A, 0xFFD2FF)
    private val fgs = listOf(
        0x000000, 0xFFFFFF, 0x808080, 0xFFD2FF, 0x0A1519, 0xFFC0CB, 0x3CD6FF, 0xE6B6F1, 0x777777, 0x222222,
    )

    @Test fun rasioDasar() {
        assertEquals(21.0, ContrastLogic.ratio(0xFFFFFF, 0x000000), 1e-9)
        assertEquals(1.0, ContrastLogic.ratio(0x123456, 0x123456), 1e-9)
        assertEquals(ContrastLogic.ratio(0x123456, 0xABCDEF), ContrastLogic.ratio(0xABCDEF, 0x123456), 1e-12)
    }

    @Test fun sudahCukupTidakBerubah() {
        assertEquals(0xFFFFFF, ContrastLogic.text(0xFFFFFF, 0x0A1519))
        assertEquals(0x000000, ContrastLogic.text(0x000000, 0xFFFFFF))
        assertEquals(0xFFFFFF, ContrastLogic.text(0xFFFFFFFF.toInt(), 0x0A1519)) // alpha dibuang
    }

    @Test fun teksMemenuhi45DiSemuaKombinasi() {
        for (bg in bgs) for (fg in fgs) {
            val out = ContrastLogic.text(fg, bg)
            assertTrue("fg=%06X bg=%06X out=%06X".format(fg, bg, out), ContrastLogic.ratio(out, bg) >= 4.5)
        }
    }

    @Test fun cincinMemenuhi3DiSemuaKombinasi() {
        for (bg in bgs) for (fg in fgs) {
            val out = ContrastLogic.ring(fg, bg)
            assertTrue("fg=%06X bg=%06X out=%06X".format(fg, bg, out), ContrastLogic.ratio(out, bg) >= 3.0)
        }
    }

    @Test fun hitamDiAtasHitamDigeserSeminimalnyaKeAbu() {
        val up = ContrastLogic.text(0x000000, 0x000000)
        assertTrue(ContrastLogic.ratio(up, 0x000000) >= 4.5)
        assertTrue(up != 0xFFFFFF) // tidak melompat ke putih
        val down = ContrastLogic.text(0xFFFFFF, 0xFFFFFF)
        assertTrue(ContrastLogic.ratio(down, 0xFFFFFF) >= 4.5)
        assertTrue(down != 0x000000)
    }

    @Test fun geserSeminimalMungkin() {
        // abu 0x777777 di atas putih: rasio ~4.48 -> hanya sedikit lebih gelap
        val out = ContrastLogic.text(0x777777, 0xFFFFFF)
        assertTrue(ContrastLogic.ratio(out, 0xFFFFFF) >= 4.5)
        assertTrue((out and 0xFF) >= 0x70) // tidak digelapkan berlebihan
    }

    @Test fun hasilTanpaAlphaDanDalamRentang() {
        for (bg in bgs) for (fg in fgs) {
            val out = ContrastLogic.text(fg, bg)
            assertEquals(0, out ushr 24)
        }
    }

    @Test fun targetTakTercapaiKembalikanTerbaik() {
        // 21:1 tidak mungkin pada bg abu: hasil = putih/hitam murni
        val out = ContrastLogic.ensure(0x808080, 0x808080, 21.0)
        assertTrue(out == 0xFFFFFF || out == 0x000000)
    }
}
