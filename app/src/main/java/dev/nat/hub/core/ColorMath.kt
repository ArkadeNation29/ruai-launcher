package dev.nat.hub.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Konversi RGB (0xRRGGBB) <-> HSL. Kotlin murni. h dalam derajat 0..360, s dan l 0..1. */
object ColorMath {
    data class Hsl(val h: Double, val s: Double, val l: Double)

    fun toHsl(rgb: Int): Hsl {
        val r = ((rgb shr 16) and 0xFF) / 255.0
        val g = ((rgb shr 8) and 0xFF) / 255.0
        val b = (rgb and 0xFF) / 255.0
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val l = (mx + mn) / 2
        val d = mx - mn
        if (d == 0.0) return Hsl(0.0, 0.0, l)
        val s = d / (1 - abs(2 * l - 1))
        val h = when (mx) {
            r -> ((g - b) / d).mod(6.0)
            g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        } * 60
        return Hsl(h, s.coerceIn(0.0, 1.0), l)
    }

    fun fromHsl(h: Double, s: Double, l: Double): Int {
        val ss = s.coerceIn(0.0, 1.0)
        val ll = l.coerceIn(0.0, 1.0)
        val c = (1 - abs(2 * ll - 1)) * ss
        val hh = (h.mod(360.0)) / 60
        val x = c * (1 - abs(hh.mod(2.0) - 1))
        val (r1, g1, b1) = when (hh.toInt()) {
            0 -> Triple(c, x, 0.0)
            1 -> Triple(x, c, 0.0)
            2 -> Triple(0.0, c, x)
            3 -> Triple(0.0, x, c)
            4 -> Triple(x, 0.0, c)
            else -> Triple(c, 0.0, x)
        }
        val m = ll - c / 2
        fun ch(v: Double) = ((v + m) * 255).roundToInt().coerceIn(0, 255)
        return (ch(r1) shl 16) or (ch(g1) shl 8) or ch(b1)
    }

    /** Selisih hue terpendek (0..180). */
    fun hueDistance(a: Double, b: Double): Double {
        val d = abs(a - b).mod(360.0)
        return if (d > 180) 360 - d else d
    }
}
