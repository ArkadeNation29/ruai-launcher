package dev.nat.hub.ui

import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import dev.nat.hub.core.ShapeId
import kotlin.math.cos
import kotlin.math.sin

/**
 * K-02 — bentuk ala Material 3 Expressive dirakit dari RoundedPolygon (mirip, bukan salinan MaterialShapes).
 * SEMUA parameter bentuk ada di sini; ubah di satu tempat ini bila tampilan perlu disetel.
 * Parameter dicek dengan merender kode pustaka asli (kotak tegak, pentagon menghadap atas, cookie bergelombang halus).
 */
object ShapeSpecs {
    /** Segi-n beraturan jari-jari 1; sudut pertama di [rotDeg] (kotak tegak = 45, pentagon menghadap atas = -90). */
    private fun ngon(n: Int, rotDeg: Double, rounding: CornerRounding): RoundedPolygon {
        val v = FloatArray(n * 2)
        for (i in 0 until n) {
            val a = Math.toRadians(rotDeg + 360.0 * i / n)
            v[2 * i] = cos(a).toFloat(); v[2 * i + 1] = sin(a).toFloat()
        }
        return RoundedPolygon(vertices = v, rounding = rounding)
    }

    /** Bintang n ujung (ujung jari-jari 1, lekuk jari-jari [inner]) dengan arah awal [rotDeg]; pembulatan terpisah ujung/lekuk. */
    private fun star(n: Int, inner: Float, rotDeg: Double, outer: CornerRounding, notch: CornerRounding = outer): RoundedPolygon {
        val v = FloatArray(n * 4)
        val per = ArrayList<CornerRounding>(n * 2)
        for (i in 0 until n * 2) {
            val r = if (i % 2 == 0) 1f else inner
            val a = Math.toRadians(rotDeg + 180.0 * i / n)
            v[2 * i] = (r * cos(a)).toFloat(); v[2 * i + 1] = (r * sin(a)).toFloat()
            per.add(if (i % 2 == 0) outer else notch)
        }
        return RoundedPolygon(vertices = v, perVertexRounding = per)
    }

    private fun cookie(n: Int, inner: Float, rotDeg: Double = -90.0) = CornerRounding(0.5f).let { star(n, inner, rotDeg, it, it) }

    fun polygon(id: ShapeId): RoundedPolygon = when (id) {
        ShapeId.ROUNDED_SQUARE -> ngon(4, 45.0, CornerRounding(0.4f, 0.4f))
        ShapeId.PENTAGON -> ngon(5, -90.0, CornerRounding(0.3f, 0.2f))
        ShapeId.COOKIE6 -> cookie(6, 0.78f)
        ShapeId.COOKIE7 -> cookie(7, 0.8f)
        ShapeId.COOKIE9 -> cookie(9, 0.8f)
        ShapeId.COOKIE12 -> cookie(12, 0.8f)
        ShapeId.SOFT_BURST -> star(10, 0.68f, -90.0, CornerRounding(0.2f, 0.2f))
        ShapeId.SUNNY -> star(8, 0.8f, -90.0, CornerRounding(0.15f))
        ShapeId.FLOWER -> star(8, 0.55f, -90.0, CornerRounding(0.4f))
        ShapeId.PUFFY -> cookie(4, 0.78f, -45.0)
        ShapeId.CIRCLE -> RoundedPolygon.circle(numVertices = 8)
    }
}
