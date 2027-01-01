package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ColorMathTest {
    @Test fun warnaDasar() {
        val red = ColorMath.toHsl(0xFF0000)
        assertEquals(0.0, red.h, 1e-9); assertEquals(1.0, red.s, 1e-9); assertEquals(0.5, red.l, 1e-9)
        assertEquals(120.0, ColorMath.toHsl(0x00FF00).h, 1e-9)
        assertEquals(240.0, ColorMath.toHsl(0x0000FF).h, 1e-9)
    }

    @Test fun abuAbuTanpaKejenuhan() {
        val g = ColorMath.toHsl(0x808080)
        assertEquals(0.0, g.s, 1e-9)
        assertEquals(0.0, ColorMath.toHsl(0x000000).s, 1e-9)
        assertEquals(0.0, ColorMath.toHsl(0xFFFFFF).s, 1e-9)
    }

    @Test fun bolakBalikTigaKanalSelisihMaksSatu() {
        val samples = listOf(0xE0B030, 0x3CB371, 0xFFC0CB, 0x0A1519, 0x65F2FF, 0x5F376A, 0x123456, 0xFEDCBA, 0x010101, 0xFEFEFE)
        for (c in samples) {
            val h = ColorMath.toHsl(c)
            val back = ColorMath.fromHsl(h.h, h.s, h.l)
            for (shift in listOf(16, 8, 0)) {
                val d = abs(((c shr shift) and 0xFF) - ((back shr shift) and 0xFF))
                assertTrue("c=%06X back=%06X".format(c, back), d <= 1)
            }
        }
    }

    @Test fun jarakHueMelingkar() {
        assertEquals(20.0, ColorMath.hueDistance(350.0, 10.0), 1e-9)
        assertEquals(180.0, ColorMath.hueDistance(0.0, 180.0), 1e-9)
        assertEquals(0.0, ColorMath.hueDistance(90.0, 90.0), 1e-9)
    }
}
