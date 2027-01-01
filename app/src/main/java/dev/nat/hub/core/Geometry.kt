package dev.nat.hub.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Geometri murni (tanpa Android) untuk tata letak bentuk: lingkaran pembungkus, tumpang tindih, kurva Bezier. */
object Geometry {
    data class Pt(val x: Float, val y: Float)
    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
        val cx get() = (left + right) / 2f
        val cy get() = (top + bottom) / 2f
    }

    fun distance(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = (ax - bx).toDouble(); val dy = (ay - by).toDouble()
        return sqrt(dx * dx + dy * dy).toFloat()
    }

    /** Dua lingkaran (pusat, jari-jari) dianggap tumpang tindih bila jarak pusat < r1 + r2 + [gap]. */
    fun overlaps(ax: Float, ay: Float, ar: Float, bx: Float, by: Float, br: Float, gap: Float = 0f): Boolean =
        distance(ax, ay, bx, by) < ar + br + gap

    /** Jarak pusat minimum agar dua lingkaran tidak bersentuhan dan menyisakan [gap]. */
    fun minCenterDistance(ar: Float, br: Float, gap: Float = 0f): Float = ar + br + gap

    fun bezier(p0: Pt, p1: Pt, p2: Pt, p3: Pt, t: Float): Pt {
        val u = 1f - t
        val a = u * u * u; val b = 3f * u * u * t; val c = 3f * u * t * t; val d = t * t * t
        return Pt(a * p0.x + b * p1.x + c * p2.x + d * p3.x, a * p0.y + b * p1.y + c * p2.y + d * p3.y)
    }

    /** Titik kurva pada t = 0..1 dalam [steps] langkah (steps+1 titik, ujung ikut). */
    fun sampleCubic(p0: Pt, p1: Pt, p2: Pt, p3: Pt, steps: Int): List<Pt> {
        val n = max(1, steps)
        return (0..n).map { bezier(p0, p1, p2, p3, it.toFloat() / n) }
    }

    fun boundsOf(points: List<Pt>): Box? {
        if (points.isEmpty()) return null
        var l = points[0].x; var r = l; var t = points[0].y; var b = t
        for (p in points) { l = min(l, p.x); r = max(r, p.x); t = min(t, p.y); b = max(b, p.y) }
        return Box(l, t, r, b)
    }

    fun maxRadius(points: List<Pt>, cx: Float, cy: Float): Float = points.maxOfOrNull { distance(it.x, it.y, cx, cy) } ?: 0f

    /**
     * Faktor pembungkus: bentuk dipas ke kotak persegi sisi s (sisi terpanjang = s, pusat kotak = pusat bentuk),
     * lalu jari-jari lingkaran pembungkus (pusat = pusat kotak) dibagi s/2. Lingkaran = 1,0; kotak penuh = √2.
     */
    fun boundFactor(points: List<Pt>): Float {
        val box = boundsOf(points) ?: return 1f
        val side = max(box.width, box.height)
        if (side <= 0f) return 1f
        return maxRadius(points, box.cx, box.cy) / (side / 2f)
    }
}
