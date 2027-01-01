package dev.nat.hub.ui

import dev.nat.hub.core.ShapeId
import dev.nat.hub.core.ShapePicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/** Memakai pustaka asli graphics-shapes: parameter bentuk yang ditolak pustaka akan merah di sini (hanya jalan di mesin Nat). */
class GameShapesTest {
    @Test fun semuaBentukTerbangun() {
        for (id in ShapeId.values()) {
            val c = GameShapes.polygon(id).cubics
            assertTrue("$id: cubic terlalu sedikit (${c.size})", c.size >= 4)
        }
    }

    @Test fun garisLuarFiniteDanTidakKosong() {
        for (id in ShapeId.values()) {
            val o = GameShapes.outline(id)
            assertTrue("$id: kosong", o.isNotEmpty())
            assertTrue("$id: ada NaN/Infinity", o.all { it.x.isFinite() && it.y.isFinite() })
        }
    }

    @Test fun faktorPembungkusDalamRentangMasuAkal() {
        val max = sqrt(2.0) + 0.01
        for (id in ShapeId.values()) {
            val f = GameShapes.boundFactor(id).toDouble()
            assertTrue("$id: faktor $f di luar 0.99..√2", f >= 0.99 && f <= max)
        }
        assertEquals(1.0, GameShapes.boundFactor(ShapeId.CIRCLE).toDouble(), 0.02)
    }

    @Test fun bentukTerpilihSemuaPunyaFaktor() {
        val ids = ShapePicker.pick(listOf("app:a", "app:b", "app:c", "app:d"))
        val f = GameShapes.boundFactors(ids)
        assertEquals(4, f.size)
        assertTrue(f.all { it in 0.99f..1.42f })
    }
}
