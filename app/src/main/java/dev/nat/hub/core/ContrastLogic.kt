package dev.nat.hub.core

import kotlin.math.pow
import kotlin.math.roundToInt

/** H6 — koreksi kontras (WCAG 2.x). Warna = Int 0xRRGGBB (alpha diabaikan). */
object ContrastLogic {
    const val TEXT_RATIO = 4.5
    const val RING_RATIO = 3.0
    private const val WHITE = 0xFFFFFF
    private const val BLACK = 0x000000

    fun luminance(rgb: Int): Double {
        fun ch(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * ch((rgb shr 16) and 0xFF) + 0.7152 * ch((rgb shr 8) and 0xFF) + 0.0722 * ch(rgb and 0xFF)
    }

    fun ratio(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    /**
     * Geser [fg] seminimal mungkin ke arah putih/hitam (mana yang lebih kontras terhadap [bg])
     * sampai rasio >= [minRatio]. Sudah memenuhi = dikembalikan apa adanya (tanpa alpha).
     * Untuk minRatio <= 4.5 selalu tercapai; di atas itu hasil terbaik (putih/hitam murni).
     */
    fun ensure(fg: Int, bg: Int, minRatio: Double): Int {
        val f = fg and 0xFFFFFF
        if (ratio(f, bg) >= minRatio) return f
        val target = if (ratio(WHITE, bg) >= ratio(BLACK, bg)) WHITE else BLACK
        for (i in 1..100) {
            val c = mix(f, target, i / 100.0)
            if (ratio(c, bg) >= minRatio) return c
        }
        return target
    }

    fun text(fg: Int, bg: Int): Int = ensure(fg, bg, TEXT_RATIO)
    fun ring(fg: Int, bg: Int): Int = ensure(fg, bg, RING_RATIO)

    private fun mix(a: Int, b: Int, t: Double): Int {
        fun c(shift: Int): Int {
            val x = (a shr shift) and 0xFF
            val y = (b shr shift) and 0xFF
            return (x + (y - x) * t).roundToInt().coerceIn(0, 255)
        }
        return (c(16) shl 16) or (c(8) shl 8) or c(0)
    }
}
