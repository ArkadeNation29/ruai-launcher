package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteRolesTest {
    private val surfaces = listOf(0x0A1519, 0x182125, 0x000000, 0xFFFFFF, 0xF6FAFE, 0x808080)

    private fun seeds(): List<Int> {
        val out = mutableListOf(0x000000, 0xFFFFFF, 0x808080, 0xFFFF00, 0xFFC0CB, 0x0A0A14, 0xE0B030, 0x3CB371, 0x010101, 0xFEFEFE)
        for (h in 0 until 360 step 15) for ((s, l) in listOf(0.2 to 0.2, 0.9 to 0.5, 1.0 to 0.9, 0.5 to 0.1, 0.35 to 0.5, 1.0 to 0.05)) {
            out += ColorMath.fromHsl(h.toDouble(), s, l)
        }
        return out
    }

    @Test fun kontrasTerpenuhiUntukSemuaSeedPermukaanDanMode() {
        for (seed in seeds()) for (surface in surfaces) for (dark in listOf(true, false)) {
            val r = PaletteRoles.derive(seed, dark, surface)
            val tag = "seed=%06X surface=%06X dark=$dark".format(seed, surface)
            assertTrue("teks $tag", ContrastLogic.ratio(r.onContainer, r.container) >= 4.5)
            assertTrue("outline $tag", ContrastLogic.ratio(r.outline, surface) >= 3.0)
            assertTrue("aksen $tag", ContrastLogic.ratio(r.accent, surface) >= 3.0)
        }
    }

    @Test fun deterministik() {
        assertEquals(PaletteRoles.derive(0xE0B030, true, 0x0A1519), PaletteRoles.derive(0xE0B030, true, 0x0A1519))
    }

    @Test fun warnaDalam24Bit() {
        for (seed in seeds()) {
            val r = PaletteRoles.derive(seed, true, 0x0A1519)
            for (c in listOf(r.container, r.onContainer, r.outline, r.accent)) assertTrue(c in 0..0xFFFFFF)
        }
    }

    @Test fun hueDipertahankanUntukBenihBerwarna() {
        for (h in 0 until 360 step 15) {
            val seed = ColorMath.fromHsl(h.toDouble(), 0.7, 0.5)
            for (dark in listOf(true, false)) {
                val r = PaletteRoles.derive(seed, dark, if (dark) 0x0A1519 else 0xF6FAFE)
                val hue = ColorMath.toHsl(r.accent).h
                assertTrue("h=$h dark=$dark hue=$hue", ColorMath.hueDistance(h.toDouble(), hue) <= 25.0)
            }
        }
    }

    @Test fun emasMLDanHijauLumiSesuaiNuansa() {
        val gold = PaletteRoles.derive(0xE0B030, true, 0x0A1519)
        assertTrue(ColorMath.hueDistance(ColorMath.toHsl(gold.accent).h, 43.0) <= 15.0)
        val green = PaletteRoles.derive(0x3CB371, true, 0x0A1519)
        assertTrue(ColorMath.hueDistance(ColorMath.toHsl(green.accent).h, 146.0) <= 15.0)
    }

    @Test fun modeGelapContainerLebihGelapDariAksen() {
        val r = PaletteRoles.derive(0x3CB371, true, 0x0A1519)
        assertTrue(ColorMath.toHsl(r.container).l < ColorMath.toHsl(r.accent).l)
    }

    @Test fun modeTerangContainerLebihTerangDariAksen() {
        val r = PaletteRoles.derive(0x3CB371, false, 0xF6FAFE)
        assertTrue(ColorMath.toHsl(r.container).l > ColorMath.toHsl(r.accent).l)
    }
}
