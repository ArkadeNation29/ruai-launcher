package dev.nat.hub.core

import kotlin.math.max
import kotlin.math.min

/** [size] = diameter nominal bentuk; [boundRadius] = jari-jari lingkaran pembungkus (dipakai untuk jarak). Koordinat dp, asal kiri-atas. */
data class PodiumItem(val rank: Int, val cx: Float, val cy: Float, val size: Float, val boundRadius: Float)
data class PodiumResult(val items: List<PodiumItem>, val width: Float, val height: Float)

/**
 * D3 (mock Dashboard) — podium Top 4 sebagai kaskade vertikal dua kolom:
 * kolom kiri #1 (atas) dan #3 (bawah), kolom kanan #2 (agak turun dari #1) dan #4 (di bawah #2).
 * Ukuran menurun per peringkat dengan rasio 1 : 0,83 : 0,65 : 0,56. Ukuran #1 dicari terbesar yang membuat
 * dua kolom tidak bertemu (celah ≥ [minGapDp]) dan tidak melebihi [maxSizeDp]; dalam satu kolom bentuk ditumpuk dengan
 * jarak lingkaran pembungkus + [minGapDp]. Dengan begitu tidak ada tumpang tindih untuk lebar berapa pun.
 * 1 game: di tengah. 2–3 game: hanya peringkat yang ada, tanpa lubang.
 */
object PodiumLayout {
    val SIZE_RATIO = doubleArrayOf(1.0, 0.83, 0.65, 0.56)
    /** Faktor pembungkus terburuk bila faktor terukur (GameShapes.boundFactors) tidak diberikan. */
    const val WORST_SHAPE_FACTOR = 1.2f

    fun compute(
        widthDp: Float,
        count: Int,
        shapeFactors: List<Float> = emptyList(),
        minGapDp: Float = 8f,
        maxSizeDp: Float = 160f,
        stagger: Float = 0.65f,
        columnGapExtraDp: Float = 0f,
    ): PodiumResult {
        val n = count.coerceIn(0, SIZE_RATIO.size)
        if (n == 0) return PodiumResult(emptyList(), widthDp, 0f)
        val w = widthDp.toDouble()
        val gap = minGapDp.toDouble()
        val colGap = gap + columnGapExtraDp.toDouble()  // celah dalam kolom (mis. ruang untuk pill waktu yang menjorok)
        // jari-jari lingkaran pembungkus per satuan ukuran #1
        val u = DoubleArray(n) { SIZE_RATIO[it] * (shapeFactors.getOrNull(it) ?: WORST_SHAPE_FACTOR).toDouble() / 2.0 }
        val leftU = listOf(0, 2).filter { it < n }.maxOf { u[it] }
        val rightU = listOf(1, 3).filter { it < n }.maxOfOrNull { u[it] } ?: 0.0
        val limit = if (n == 1) w / (2.0 * leftU) else (w - gap) / (2.0 * leftU + 2.0 * rightU)
        val s = max(0.0, min(maxSizeDp.toDouble(), limit))
        val r = DoubleArray(n) { u[it] * s }

        val x = DoubleArray(n)
        val y = DoubleArray(n)
        if (n == 1) {
            x[0] = w / 2.0
        } else {
            val xl = leftU * s
            val xr = w - rightU * s
            for (i in 0 until n) x[i] = if (i % 2 == 0) xl else xr
        }
        y[0] = r[0]
        if (n > 1) y[1] = y[0] + stagger * s
        if (n > 2) y[2] = y[0] + r[0] + colGap + r[2]
        if (n > 3) y[3] = y[1] + r[1] + colGap + r[3]

        var top = Double.MAX_VALUE
        var bottom = -Double.MAX_VALUE
        for (i in 0 until n) { top = min(top, y[i] - r[i]); bottom = max(bottom, y[i] + r[i]) }
        val items = (0 until n).map { i ->
            PodiumItem(i + 1, x[i].toFloat(), (y[i] - top).toFloat(), (s * SIZE_RATIO[i]).toFloat(), r[i].toFloat())
        }
        return PodiumResult(items, widthDp, (bottom - top).toFloat())
    }
}
