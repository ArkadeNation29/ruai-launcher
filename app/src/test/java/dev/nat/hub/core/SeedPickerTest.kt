package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedPickerTest {
    private fun sw(rgb: Int, pop: Int) = Swatch(rgb, pop)

    @Test fun kosongNull() {
        assertNull(SeedPicker.pick(emptyList()))
    }

    @Test fun hitamPutihDanAbuAbuNull() {
        assertNull(SeedPicker.pick(listOf(sw(0x000000, 900), sw(0xFFFFFF, 800), sw(0x808080, 700), sw(0x303030, 50))))
    }

    @Test fun hampirHitamDanHampirPutihDibuangWalauJenuh() {
        assertNull(SeedPicker.pick(listOf(sw(0x0A0A14, 1000), sw(0xFAFAFF, 1000))))
    }

    @Test fun emasMenangAtasLatarAbuYangLebihBanyak() {
        val out = SeedPicker.pick(listOf(sw(0x303030, 5000), sw(0xE0B030, 400), sw(0xF0F0F0, 3000)))
        assertEquals(0xE0B030, out)
    }

    @Test fun populasiBerpengaruhPadaWarnaSamaJenuh() {
        val out = SeedPicker.pick(listOf(sw(0x3CB371, 900), sw(0xE0B030, 100)))
        assertEquals(0x3CB371, out)
    }

    @Test fun jenuhMengalahkanPucatBilaPopulasiSetara() {
        val out = SeedPicker.pick(listOf(sw(0xB0A8A0, 500), sw(0x2060E0, 500)))
        assertEquals(0x2060E0, out)
    }

    @Test fun pastelMasihLolos() {
        assertEquals(0xFFC0CB, SeedPicker.pick(listOf(sw(0xFFC0CB, 100), sw(0xFFFFFF, 900))))
    }

    @Test fun pixelArtSedikitWarna() {
        assertEquals(0xCC3322, SeedPicker.pick(listOf(sw(0x000000, 300), sw(0xCC3322, 120), sw(0xFFFFFF, 200))))
    }

    @Test fun alphaDiBuangDanDeterministik() {
        val a = listOf(sw(0xFFE0B030.toInt(), 400), sw(0x3CB371, 400))
        val b = a.reversed()
        assertEquals(SeedPicker.pick(a), SeedPicker.pick(b))
        assertTrue(SeedPicker.pick(a)!! <= 0xFFFFFF)
    }

    @Test fun populasiNolTetapDihitung() {
        assertEquals(0x3CB371, SeedPicker.pick(listOf(sw(0x3CB371, 0))))
    }
}
