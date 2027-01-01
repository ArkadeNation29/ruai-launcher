package dev.nat.hub.core

import kotlin.math.abs

/** Satu swatch hasil kuantisasi gambar (dari Palette di sisi Android). */
data class Swatch(val rgb: Int, val population: Int)

/**
 * H6 — memilih warna benih dari swatch. Abu-abu, hampir hitam, dan hampir putih dibuang
 * (ikon hitam-putih/monokrom/pixel art tanpa warna -> null -> pakai warna netral Material You).
 * Skor = populasi x kejenuhan x kedekatan ke kecerahan menengah; seri dipecah deterministik.
 */
object SeedPicker {
    const val MIN_SATURATION = 0.18
    const val MIN_LIGHTNESS = 0.10
    const val MAX_LIGHTNESS = 0.92

    fun pick(swatches: List<Swatch>): Int? {
        val scored = swatches.mapNotNull { sw ->
            val rgb = sw.rgb and 0xFFFFFF
            val hsl = ColorMath.toHsl(rgb)
            if (hsl.s < MIN_SATURATION || hsl.l < MIN_LIGHTNESS || hsl.l > MAX_LIGHTNESS) return@mapNotNull null
            val pop = maxOf(sw.population, 1).toDouble()
            val score = pop * (0.25 + hsl.s) * (1.0 - abs(hsl.l - 0.5) * 1.2)
            Triple(rgb, score, hsl.s)
        }
        return scored.maxWithOrNull(compareBy<Triple<Int, Double, Double>> { it.second }.thenBy { it.third }.thenBy { -it.first })?.first
    }
}
