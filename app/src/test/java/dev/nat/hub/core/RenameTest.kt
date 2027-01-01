package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RenameTest {
    private fun v(id: String, entry: String, size: Long, mtime: Long, head: String = "") = VariantRef(id, entry, Fp(size, mtime, head))

    @Test fun fnv64NilaiBaku() {
        assertEquals("cbf29ce484222325", Fnv64.hex(Fnv64.hash(ByteArray(0))))
        assertEquals("af63dc4c8601ec8c", Fnv64.hex(Fnv64.hash("a".toByteArray())))
        assertEquals("af63dc4c8601ec8c", Fnv64.hex(Fnv64.hash("abc".toByteArray(), 1)))
    }

    @Test fun gantiNamaDalamSatuEntriCocokLewatUkuranDanWaktuUbah() {
        val old = listOf(v("emu:pce:Bonk (USA).pce", "emu:pce:bonk", 524288, 1000L))
        val new = listOf(v("emu:pce:Bonk (Europe).pce", "emu:pce:bonk", 524288, 1000L))
        val p = RenamePlanner.build(old, new)
        assertEquals(mapOf("emu:pce:Bonk (USA).pce" to "emu:pce:Bonk (Europe).pce"), p.variantMoves)
        assertTrue(p.entryMoves.isEmpty())                       // entri sama, hanya varian yang pindah
    }

    @Test fun pindahKeSubfolderDenganSalinanWaktuUbahBerubahCocokLewatHash() {
        val old = listOf(v("emu:pce:a.pce", "emu:pce:a", 4096, 1000L, "h1"))
        val new = listOf(v("emu:pce:Sub/a.pce", "emu:pce:a", 4096, 9999L, "h1"))
        assertEquals(mapOf("emu:pce:a.pce" to "emu:pce:Sub/a.pce"), RenamePlanner.build(old, new).variantMoves)
    }

    @Test fun judulBerubahMemindahkanDataEntriJuga() {
        val old = listOf(v("emu:pce:Bonk.pce", "emu:pce:bonk", 100, 1L))
        val new = listOf(v("emu:pce:PC Genjin.pce", "emu:pce:pc genjin", 100, 1L))
        val p = RenamePlanner.build(old, new)
        assertEquals(mapOf("emu:pce:bonk" to "emu:pce:pc genjin"), p.entryMoves)
    }

    @Test fun ukuranBerbedaTidakCocok() {
        val r = RenamePlanner.build(listOf(v("a", "ea", 100, 1L, "h")), listOf(v("b", "eb", 101, 1L, "h")))
        assertTrue(r.variantMoves.isEmpty())
    }

    @Test fun waktuUbahBerbedaTanpaHashTidakCocok() {
        assertTrue(RenamePlanner.build(listOf(v("a", "ea", 100, 1L)), listOf(v("b", "eb", 100, 2L))).variantMoves.isEmpty())
    }

    @Test fun berkasKembarDuaDuanyaDilewati() {
        val old = listOf(v("x1", "e", 100, 1L, "h"), v("x2", "e", 100, 1L, "h"))     // dua salinan identik hilang
        val new = listOf(v("y1", "e", 100, 1L, "h"), v("y2", "e", 100, 1L, "h"))
        assertTrue(RenameMatcher.match(old, new).isEmpty())
    }

    @Test fun satuHilangDuaMunculDilewati() {
        val old = listOf(v("a", "e", 100, 1L, "h"))
        val new = listOf(v("b", "e", 100, 1L, "h"), v("c", "e", 100, 1L, "h"))
        assertTrue(RenameMatcher.match(old, new).isEmpty())
    }

    @Test fun beberapaPemindahanTerpisahDikenaliSekaligus() {
        val old = listOf(v("a", "ea", 100, 1L), v("b", "eb", 200, 2L), v("keep", "ek", 300, 3L))
        val new = listOf(v("a2", "ea", 100, 1L), v("b2", "eb", 200, 2L), v("keep", "ek", 300, 3L), v("baru", "en", 400, 4L))
        assertEquals(mapOf("a" to "a2", "b" to "b2"), RenameMatcher.match(old, new))
    }

    @Test fun tanpaSidikJariDiabaikan() {
        val old = listOf(VariantRef("emu:lemuroid:5", "emu:lemuroid:x", null))
        val new = listOf(VariantRef("emu:lemuroid:6", "emu:lemuroid:y", null), VariantRef("z", "e", Fp(-1, 0)))
        assertTrue(RenamePlanner.build(old, new).variantMoves.isEmpty())
    }

    @Test fun entriLamaMasihAdaTidakDipindah() {
        // satu varian pindah ke entri lain, tetapi entri lama masih punya varian lain -> data entri TIDAK dicuri
        val old = listOf(v("a", "ea", 100, 1L), v("b", "ea", 200, 2L))
        val new = listOf(v("a2", "ec", 100, 1L), v("b", "ea", 200, 2L))
        val p = RenamePlanner.build(old, new)
        assertEquals(mapOf("a" to "a2"), p.variantMoves); assertTrue(p.entryMoves.isEmpty())
    }

    @Test fun entriBaruSudahAdaTidakDitimpa() {
        val old = listOf(v("a", "ea", 100, 1L), v("c", "ec", 50, 5L))
        val new = listOf(v("a2", "ec", 100, 1L), v("c", "ec", 50, 5L))
        assertTrue(RenamePlanner.build(old, new).entryMoves.isEmpty())
    }

    @Test fun j2meFolderDiGantiNamaEntriSama() {
        val old = listOf(v("j2me:tetris_240", "j2me:tetris|nokia", 812, 77L, "c1"))
        val new = listOf(v("j2me:Tetris", "j2me:tetris|nokia", 812, 77L, "c1"))
        val p = RenamePlanner.build(old, new)
        assertEquals(mapOf("j2me:tetris_240" to "j2me:Tetris"), p.variantMoves); assertTrue(p.entryMoves.isEmpty())
    }

    // ---- pemindahan kunci prefs ----
    private val day = "20000"
    private val prefs: Map<String, Any?> = mapOf(
        "t:v1" to 6000L, "l:v1" to 500L, "hs:v1" to 400L, "hub:v1" to 300L, "d:$day:v1" to 6000L, "d:20001:v1" to 100L,
        "t:v2" to 1000L, "l:v2" to 900L, "d:$day:v2" to 50L,
        "ms:e1" to "status:finished", "pf:e1" to "pce", "ut:e1" to setOf("fav", "rpg"), "n:e1" to "Nama Saya", "v:e1" to "v1", "pal:e1" to "x", "ke:e1" to "memo", "mc:e1" to "1|2|0|",
        "hidden" to setOf("v1", "z"), "known" to setOf("e1", "q"), "ge" to setOf("e1"), "pending" to setOf("e1"),
        "t:lain" to 9L, "ms:lain" to "status:ongoing",
    )

    @Test fun dataVarianPindahDanDijumlahkan() {
        val ops = RenameKeys.plan(prefs, mapOf("v1" to "v2"), emptyMap())
        assertEquals(7000L, ops.put["t:v2"]); assertEquals(900L, ops.put["l:v2"]); assertEquals(400L, ops.put["hs:v2"]); assertEquals(300L, ops.put["hub:v2"])
        assertEquals(6050L, ops.put["d:$day:v2"]); assertEquals(100L, ops.put["d:20001:v2"])
        assertTrue(listOf("t:v1", "l:v1", "hs:v1", "hub:v1", "d:$day:v1", "d:20001:v1").all { it in ops.remove })
        assertFalse("t:lain" in ops.remove || "t:v2" in ops.remove)
    }

    @Test fun himpunanMengikutiIdBaru() {
        val ops = RenameKeys.plan(prefs, mapOf("v1" to "v2"), mapOf("e1" to "e9"))
        assertEquals(setOf("v2", "z"), ops.put["hidden"]); assertEquals(setOf("e9", "q"), ops.put["known"])
        assertEquals(setOf("e9"), ops.put["ge"]); assertEquals(setOf("e9"), ops.put["pending"])
    }

    @Test fun dataEntriDisalinDanYangLamaDibersihkan() {
        val ops = RenameKeys.plan(prefs, mapOf("v1" to "v2"), mapOf("e1" to "e9"))
        assertEquals("status:finished", ops.put["ms:e9"]); assertEquals("pce", ops.put["pf:e9"])
        assertEquals(setOf("fav", "rpg"), ops.put["ut:e9"]); assertEquals("Nama Saya", ops.put["n:e9"])
        assertEquals("v2", ops.put["v:e9"])                                   // varian terakhir ikut diganti
        assertTrue(listOf("ms:e1", "pf:e1", "ut:e1", "n:e1", "v:e1", "pal:e1", "ke:e1", "mc:e1").all { it in ops.remove })
        assertFalse("ms:lain" in ops.remove)
    }

    @Test fun dataEntriBaruYangSudahAdaTidakDitimpa() {
        val p2 = prefs + mapOf("ms:e9" to "status:ongoing", "ut:e9" to setOf("lama"))
        val ops = RenameKeys.plan(p2, emptyMap(), mapOf("e1" to "e9"))
        assertFalse(ops.put.containsKey("ms:e9")); assertFalse(ops.put.containsKey("ut:e9"))
        assertEquals("Nama Saya", ops.put["n:e9"])
    }

    @Test fun tanpaPemindahanTidakAdaPerubahan() {
        val ops = RenameKeys.plan(prefs, emptyMap(), emptyMap())
        assertTrue(ops.remove.isEmpty() && ops.put.isEmpty())
    }

    @Test fun siklusDibuangTanpaMerusakData() {
        val ops = RenameKeys.plan(mapOf("t:a" to 10L, "t:b" to 5L), mapOf("a" to "b", "b" to "a"), emptyMap())
        assertTrue(ops.remove.isEmpty() && ops.put.isEmpty())
    }

    @Test fun pemindahanBerantaiTidakMenggandakan() {
        val ops = RenameKeys.plan(mapOf("t:a" to 10L, "t:b" to 5L), mapOf("a" to "b", "b" to "c"), emptyMap())
        assertEquals(15L, ops.put["t:c"]); assertFalse(ops.put.containsKey("t:b")); assertTrue("t:a" in ops.remove && "t:b" in ops.remove)
    }
}
