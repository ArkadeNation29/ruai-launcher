package dev.nat.hub.core

import dev.nat.hub.core.Geometry.Pt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GeometryTest {
    @Test fun jarakTigaEmpatLima() {
        assertEquals(5.0, Geometry.distance(0f, 0f, 3f, 4f).toDouble(), 1e-5)
    }

    @Test fun tumpangTindihDanCelah() {
        assertTrue(Geometry.overlaps(0f, 0f, 5f, 9f, 0f, 5f))
        assertFalse(Geometry.overlaps(0f, 0f, 5f, 10f, 0f, 5f))
        assertTrue(Geometry.overlaps(0f, 0f, 5f, 10f, 0f, 5f, gap = 1f))
        assertEquals(18f, Geometry.minCenterDistance(5f, 5f, 8f), 0f)
    }

    @Test fun bezierGarisLurus() {
        val p = Geometry.bezier(Pt(0f, 0f), Pt(1f / 3f, 1f / 3f), Pt(2f / 3f, 2f / 3f), Pt(1f, 1f), 0.5f)
        assertEquals(0.5, p.x.toDouble(), 1e-4); assertEquals(0.5, p.y.toDouble(), 1e-4)
    }

    @Test fun sampleCubicUjungIkutDanJumlahBenar() {
        val s = Geometry.sampleCubic(Pt(0f, 0f), Pt(0f, 1f), Pt(1f, 1f), Pt(1f, 0f), 10)
        assertEquals(11, s.size)
        assertEquals(Pt(0f, 0f), s.first()); assertEquals(1.0, s.last().x.toDouble(), 1e-5)
        assertEquals(1, Geometry.sampleCubic(Pt(0f, 0f), Pt(0f, 0f), Pt(1f, 1f), Pt(1f, 1f), 0).size - 1)
    }

    @Test fun boundsOfKosongNullDanKotak() {
        assertNull(Geometry.boundsOf(emptyList()))
        val b = Geometry.boundsOf(listOf(Pt(-2f, 1f), Pt(4f, -3f), Pt(0f, 5f)))!!
        assertEquals(-2f, b.left, 0f); assertEquals(-3f, b.top, 0f); assertEquals(4f, b.right, 0f); assertEquals(5f, b.bottom, 0f)
        assertEquals(1f, b.cx, 0f); assertEquals(1f, b.cy, 0f)
    }

    @Test fun faktorPembungkusLingkaranSatu() {
        val pts = (0 until 360).map { Pt(3f + 2f * cos(it * PI / 180).toFloat(), -1f + 2f * sin(it * PI / 180).toFloat()) }
        assertEquals(1.0, Geometry.boundFactor(pts).toDouble(), 0.01)
    }

    @Test fun faktorPembungkusKotakPenuhAkarDua() {
        val pts = listOf(Pt(0f, 0f), Pt(10f, 0f), Pt(10f, 10f), Pt(0f, 10f))
        assertEquals(sqrt(2.0), Geometry.boundFactor(pts).toDouble(), 1e-4)
        assertEquals(1.0, Geometry.boundFactor(emptyList()).toDouble(), 0.0)
    }
}
