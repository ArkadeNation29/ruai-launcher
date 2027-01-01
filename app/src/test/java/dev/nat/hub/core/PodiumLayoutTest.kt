package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class PodiumLayoutTest {
    private val widths = listOf(320f, 360f, 411f, 600f, 720f, 840f)
    private val factorSet = listOf(1.0f, 1.2f, 1.4142f)

    private fun combos(n: Int): List<List<Float>> =
        if (n == 0) listOf(emptyList()) else combos(n - 1).flatMap { c -> factorSet.map { c + it } }

    @Test fun nolGame() {
        val r = PodiumLayout.compute(360f, 0)
        assertTrue(r.items.isEmpty()); assertEquals(0f, r.height, 0f)
    }

    @Test fun tanpaTumpangTindihLebar320Sampai840KombinasiTerburuk() {
        for (w in widths) for (c in combos(4)) {
            val r = PodiumLayout.compute(w, 4, c, minGapDp = 8f)
            for (i in r.items.indices) for (j in i + 1 until r.items.size) {
                val a = r.items[i]; val b = r.items[j]
                val d = hypot((a.cx - b.cx).toDouble(), (a.cy - b.cy).toDouble())
                assertTrue("w=$w f=$c: #${a.rank} dan #${b.rank} jarak $d < ${a.boundRadius + b.boundRadius + 8f}", d >= a.boundRadius + b.boundRadius + 8f - 1e-3)
            }
        }
    }

    @Test fun semuaMasukDalamLebarDanTinggi() {
        for (w in widths) for (c in combos(4)) {
            val r = PodiumLayout.compute(w, 4, c)
            for (it in r.items) {
                assertTrue("w=$w f=$c #${it.rank} keluar kiri", it.cx - it.boundRadius >= -1e-3f)
                assertTrue("w=$w f=$c #${it.rank} keluar kanan", it.cx + it.boundRadius <= w + 1e-3f)
                assertTrue("w=$w f=$c #${it.rank} keluar atas", it.cy - it.boundRadius >= -1e-3f)
                assertTrue("w=$w f=$c #${it.rank} keluar bawah", it.cy + it.boundRadius <= r.height + 1e-3f)
            }
        }
    }

    @Test fun ukuranMenurunDenganRasioMock() {
        val s = PodiumLayout.compute(411f, 4, listOf(1f, 1f, 1f, 1f)).items.map { it.size.toDouble() }
        assertTrue(s[0] > s[1] && s[1] > s[2] && s[2] > s[3])
        assertEquals(0.83, s[1] / s[0], 1e-3); assertEquals(0.65, s[2] / s[0], 1e-3); assertEquals(0.56, s[3] / s[0], 1e-3)
    }

    @Test fun duaKolomKiriKananDanKaskadeVertikal() {
        val it = PodiumLayout.compute(411f, 4, listOf(1f, 1f, 1f, 1f)).items
        assertEquals(it[0].cx, it[2].cx, 1e-3f)              // #1 dan #3 sekolom (kiri)
        assertEquals(it[1].cx, it[3].cx, 1e-3f)              // #2 dan #4 sekolom (kanan)
        assertTrue(it[0].cx < it[1].cx)
        assertTrue("#2 harus lebih rendah dari #1", it[1].cy > it[0].cy)
        assertTrue("#3 di bawah #1", it[2].cy > it[0].cy)
        assertTrue("#4 di bawah #2", it[3].cy > it[1].cy)
    }

    @Test fun satuGameDiTengah() {
        val r = PodiumLayout.compute(360f, 1, listOf(1.2f))
        assertEquals(1, r.items.size); assertEquals(180f, r.items[0].cx, 1e-3f)
        assertTrue(r.items[0].boundRadius * 2 <= 360f + 1e-3f)
    }

    @Test fun duaSampaiTigaTanpaLubangPeringkatBerurut() {
        for (n in 2..3) {
            val r = PodiumLayout.compute(360f, n)
            assertEquals((1..n).toList(), r.items.map { it.rank })
        }
    }

    @Test fun ukuranTidakMelebihiMaks() {
        val r = PodiumLayout.compute(1200f, 4, maxSizeDp = 160f)
        assertTrue(r.items[0].size <= 160f + 1e-3f)
    }

    @Test fun nomor1TetapBisaDibacaDi320() {
        assertTrue(PodiumLayout.compute(320f, 4).items[0].size >= 80f)
    }

    @Test fun faktorBentukLebihBesarMemperkecilUkuran() {
        val a = PodiumLayout.compute(360f, 4, listOf(1f, 1f, 1f, 1f)).items[0].size
        val b = PodiumLayout.compute(360f, 4, listOf(1.4f, 1.4f, 1.4f, 1.4f)).items[0].size
        assertTrue(b < a)
    }

    @Test fun deterministik() {
        assertEquals(PodiumLayout.compute(411f, 4, listOf(1f, 1.2f, 1.3f, 1.1f)), PodiumLayout.compute(411f, 4, listOf(1f, 1.2f, 1.3f, 1.1f)))
    }

    @Test fun celahTambahanDalamKolomMenjauhkanNomor3DanNomor4() {
        val f = listOf(1f, 1f, 1f, 1f)
        val a = PodiumLayout.compute(360f, 4, f)
        val b = PodiumLayout.compute(360f, 4, f, columnGapExtraDp = 16f)
        assertEquals(16.0, ((b.items[2].cy - b.items[0].cy) - (a.items[2].cy - a.items[0].cy)).toDouble(), 1e-3)
        assertEquals(16.0, ((b.items[3].cy - b.items[1].cy) - (a.items[3].cy - a.items[1].cy)).toDouble(), 1e-3)
        assertEquals(a.items[0].size, b.items[0].size, 0f)
    }
}
