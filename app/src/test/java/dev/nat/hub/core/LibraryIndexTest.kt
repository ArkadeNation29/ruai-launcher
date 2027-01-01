package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryIndexTest {
    private val games = listOf(
        IndexGame("j2me:tetris|nokia", "Tetris", "J2ME", "tetris_240x320", 1700000000000L, "", "j2me",
            listOf(IndexVariant("j2me:tetris_240x320", "240×320", "tetris_240x320", ""), IndexVariant("j2me:tetris_176x208", "176×208", "tetris_176x208", ""))),
        IndexGame("emu:pce:bonk", "Bonk's Adventure\tTurbo\\Duo", "EMU", "pce", 5L, "PCE.emu", "pce",
            listOf(IndexVariant("emu:pce:Sub/Bonk (USA).pce", "USA", "Sub/Bonk (USA).pce", "Bonk (USA)", 524288L, 1700000001234L, "af63dc4c8601ec8c"))),
        IndexGame("emu:lemuroid:77", "Baris\nBaru dan \r kutip \"x\" 'y'", "EMU", "lemuroid", 0L, "Lemuroid", null, emptyList()),
    )
    private val dirs = DirSnapshot(linkedMapOf("/storage/emulated/0/Games" to 123L, "/storage/emulated/0/Games/Sub dir" to DirCheck.MISSING, "/x\ty" to 7L))

    @Test fun bolakBalikTermasukKarakterKhusus() {
        val idx = LibraryIndex(42L, 99L, games, dirs)
        assertEquals(idx, IndexCodec.decode(IndexCodec.encode(idx)))
    }

    @Test fun indeksKosongBolakBalik() {
        val idx = LibraryIndex(1L, 2L, emptyList(), DirSnapshot(emptyMap()))
        assertEquals(idx, IndexCodec.decode(IndexCodec.encode(idx)))
    }

    @Test fun judulTidakPernahMengandungTabAtauNewlineMentahDiBerkas() {
        val text = IndexCodec.encode(LibraryIndex(1L, 2L, games, dirs))
        for (line in text.split('\n')) assertTrue(line.length < 400)
        assertEquals(8, text.split('\n').first { it.startsWith("G\t") && "Bonk" in it }.split('\t').size)
    }

    @Test fun platformNullDanKosongTetapNull() {
        val g = IndexCodec.decode(IndexCodec.encode(LibraryIndex(1L, 2L, games, dirs)))!!.games
        assertNull(g[2].platform); assertEquals("pce", g[1].platform)
    }

    @Test fun rusakApaPunMenjadiNull() {
        val good = IndexCodec.encode(LibraryIndex(1L, 2L, games, dirs))
        assertNull(IndexCodec.decode(""))
        assertNull(IndexCodec.decode("BUKAN\n" + good.substringAfter('\n')))
        assertNull(IndexCodec.decode(good.replace("G\temu:pce:bonk", "G\temu:pce:bonk\textra")))     // field berlebih
        assertNull(IndexCodec.decode(good.replace("\nA\t1\t2", "\nA\tx\t2")))                       // angka rusak
        assertNull(IndexCodec.decode("GRIDX2\nV\ta\tb\tc\td\t1\t2\th\n"))                                       // varian tanpa game
        assertNull(IndexCodec.decode("GRIDX2\nA\t1\t2\nQ\tapa\n"))                                     // baris tak dikenal
        assertNull(IndexCodec.decode("GRIDX2\nD\t/a\\\t5\n"))                                          // escape menggantung
        assertNull(IndexCodec.decode("GRIDX2\nD\t/a\t5\n"))                                            // tanpa baris A
    }

    @Test fun potonganBerkasDiTengahTidakMenghasilkanDataSetengah() {
        val good = IndexCodec.encode(LibraryIndex(1L, 2L, games, dirs))
        for (cut in listOf(good.length - 3, good.length / 2, good.length / 3)) {
            val r = IndexCodec.decode(good.substring(0, cut))
            assertTrue("cut=$cut", r == null || r.games.size <= games.size)   // tidak boleh melempar
        }
    }

    @Test fun cekFolderBerubahHilangDanBaru() {
        val snap = DirSnapshot(mapOf("/r" to 10L, "/r/a" to 20L, "/r/gone" to 30L, "/r/was-missing" to DirCheck.MISSING))
        val now = mapOf("/r" to 10L, "/r/a" to 21L, "/r/was-missing" to 5L)
        val r = DirCheck.changed(snap) { now[it] ?: DirCheck.MISSING }
        assertEquals(listOf("/r/a", "/r/gone", "/r/was-missing"), r)
    }

    @Test fun cekFolderTakBerubahKosong() {
        val snap = DirSnapshot(mapOf("/r" to 10L, "/r/x" to DirCheck.MISSING))
        assertTrue(DirCheck.changed(snap) { if (it == "/r") 10L else DirCheck.MISSING }.isEmpty())
        assertTrue(DirCheck.changed(DirSnapshot(emptyMap())) { 1L }.isEmpty())
    }

    @Test fun rencanaPindaiSemuaCabang() {
        val m = StoragePlan.VERIFY_INTERVAL_MS
        fun a(ok: Boolean = true, idx: Boolean = true, first: Boolean = false, last: Long? = null, now: Long = 100 * m, force: Boolean = false) =
            StoragePlan.action(ok, idx, first, last, now, force)
        assertEquals(StorageAction.SKIP, a(ok = false, force = true))               // tanpa izin tidak memindai walau manual
        assertEquals(StorageAction.SCAN, a(force = true, idx = false, first = true)) // manual selalu pindai
        assertEquals(StorageAction.FIRST_RUN, a(idx = false, first = true))          // pemakai baru: tidak auto-detect
        assertEquals(StorageAction.SCAN, a(idx = false, first = false))              // pemakai lama tanpa indeks: pindai sekali
        assertEquals(StorageAction.VERIFY, a(last = null))                           // cold start
        assertEquals(StorageAction.SKIP, a(last = 100 * m - 5 * 60_000L))            // baru dicek
        assertEquals(StorageAction.VERIFY, a(last = 100 * m - m))                    // tepat 30 menit
        assertEquals(StorageAction.VERIFY, a(last = 101 * m))                        // jam mundur
    }

    @Test fun indeksVersiLamaDitolakSupayaDipindaiUlang() {
        assertNull(IndexCodec.decode("GRIDX1\nA\t1\t2\n"))
    }

    @Test fun sidikJariVarianBolakBalik() {
        val idx = LibraryIndex(1L, 2L, games, dirs)
        val v = IndexCodec.decode(IndexCodec.encode(idx))!!.games[1].variants[0]
        assertEquals(524288L, v.size); assertEquals(1700000001234L, v.mtime); assertEquals("af63dc4c8601ec8c", v.head)
        assertEquals(-1L, IndexCodec.decode(IndexCodec.encode(idx))!!.games[0].variants[0].size)
    }
}
