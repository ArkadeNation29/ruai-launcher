package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MissingScanTest {
    private val day = 24L * 60 * 60 * 1000
    private val healthyAll = mapOf("app" to true, "j2me" to true, "emu:nes" to true)

    private fun run(ids: Set<String>, present: Set<String>, health: Map<String, Boolean>, st: Map<String, MissingState>, now: Long) =
        MissingScan.process(ids, present, health, st, now)

    @Test fun sumberDariIdEntri() {
        assertEquals("app", MissingScan.sourceOf("app:com.x.y"))
        assertEquals("j2me", MissingScan.sourceOf("j2me:tetris"))
        assertEquals("emu:nes", MissingScan.sourceOf("emu:nes:contra"))
        assertNull(MissingScan.sourceOf("emu:nes")); assertNull(MissingScan.sourceOf("lain:x")); assertNull(MissingScan.sourceOf(""))
    }

    @Test fun entriAdaMenghapusSemuaStatus() {
        val st = mapOf("app:a" to MissingState(5 * day, 100L, false, null))
        val r = run(setOf("app:a"), setOf("app:a"), healthyAll, st, 200L)
        assertTrue(r.states.isEmpty() && r.warn.isEmpty() && r.delete.isEmpty())
    }

    @Test fun empatBelasHariSehatMenghasilkanPeringatanSekali() {
        var st = emptyMap<String, MissingState>()
        var warns = 0
        for (d in 0..15) { // satu scan per hari, game tidak ada
            val r = run(setOf("app:a"), emptySet(), healthyAll, st, d * day)
            st = r.states; warns += r.warn.size
        }
        assertEquals(1, warns)
        assertTrue(st.getValue("app:a").warned)
    }

    @Test fun izinDicabutDuaPuluhHariTidakMenghitungApaPun() {
        val noPerm = mapOf("app" to true, "j2me" to false, "emu:nes" to false)
        var st = emptyMap<String, MissingState>()
        for (d in 0..20) {
            val r = run(setOf("j2me:a", "emu:nes:b"), emptySet(), noPerm, st, d * day)
            st = r.states
            assertTrue(r.warn.isEmpty() && r.delete.isEmpty())
        }
        assertTrue(st.values.all { it.missingHealthyMs == 0L })
    }

    @Test fun penghapusanMassalMustahilSaatSumberTidakSehat() {
        val ids = (1..200).map { "j2me:g$it" }.toSet()
        var st = ids.associateWith { MissingState(20 * day, 0L, true, 0L) }   // semua sudah lewat 14 hari, peringatan terlihat
        val r = run(ids, emptySet(), mapOf("j2me" to false), st, 100 * day)
        assertTrue(r.delete.isEmpty() && r.warn.isEmpty())
    }

    @Test fun hapusHanyaSetelahPeringatanTerlihatDanTigaPuluhJamTerlewati() {
        val ids = setOf("app:a")
        // 14 hari sehat -> peringatan
        var st = run(ids, emptySet(), healthyAll, run(ids, emptySet(), healthyAll, emptyMap(), 0L).states, 15 * day).states
        assertTrue(st.getValue("app:a").warned)
        // belum terlihat -> tidak pernah hapus
        assertTrue(run(ids, emptySet(), healthyAll, st, 40 * day).delete.isEmpty())
        // terlihat -> tunggu 24 jam
        st = mapOf("app:a" to MissingLifecycle.markWarningSeen(st.getValue("app:a"), 41 * day))
        assertTrue(run(ids, emptySet(), healthyAll, st, 41 * day + day - 1).delete.isEmpty())
        assertEquals(setOf("app:a"), run(ids, emptySet(), healthyAll, st, 42 * day).delete)
    }

    @Test fun gameKembaliMembatalkanPeringatan() {
        val st = mapOf("app:a" to MissingState(16 * day, 0L, true, day))
        val r = run(setOf("app:a"), setOf("app:a"), healthyAll, st, 50 * day)
        assertTrue(r.states.isEmpty() && r.delete.isEmpty())
    }

    @Test fun jamMundurDihitungNol() {
        val st = mapOf("app:a" to MissingState(3 * day, 10 * day, false, null))
        val r = run(setOf("app:a"), emptySet(), healthyAll, st, 5 * day)
        assertEquals(3 * day, r.states.getValue("app:a").missingHealthyMs)
    }

    @Test fun sumberTakDikenalDanIdAsingDiabaikan() {
        val r = run(setOf("lain:x", "emu:nes"), emptySet(), healthyAll, emptyMap(), day)
        assertTrue(r.states.isEmpty() && r.warn.isEmpty())
        val r2 = run(setOf("emu:snes:a"), emptySet(), healthyAll, emptyMap(), day)   // sumber tak ada di peta = tidak sehat
        assertTrue(r2.states.isEmpty() && r2.warn.isEmpty() && r2.delete.isEmpty())
    }

    @Test fun entriSebagianHilangTidakTersentuhBilaAdaDiScan() {
        // varian hilang != entri hilang: pemanggil mengirim id entri sebagai "ada" bila minimal satu varian ada
        val r = run(setOf("j2me:t"), setOf("j2me:t"), healthyAll, emptyMap(), 10 * day)
        assertFalse(r.states.containsKey("j2me:t"))
    }

    // ---- pengaman SD card: banyak game satu sumber hilang sekaligus ----
    private fun many(src: String, n: Int) = (1..n).map { "$src$it" }.toSet()

    @Test fun limaDariDelapanHilangSekaligusDianggapJanggal() {
        val ids = many("j2me:g", 8)
        val present = ids.take(3).toSet()
        assertEquals(setOf("j2me"), MissingScan.suspectSources(ids, present))
        val r = run(ids, present, healthyAll, emptyMap(), 100 * day)
        assertTrue(r.states.isEmpty() && r.warn.isEmpty() && r.delete.isEmpty())   // tidak ada yang dihitung
        assertEquals(setOf("j2me"), r.suspect)
    }

    @Test fun empatHilangDiBawahBatasMinimalTetapDihitung() {
        val ids = many("j2me:g", 8)
        val present = ids.drop(4).toSet()      // 4 hilang dari 8
        assertTrue(MissingScan.suspectSources(ids, present).isEmpty())
        assertEquals(4, run(ids, present, healthyAll, emptyMap(), 5 * day).states.size)
    }

    @Test fun limaDariDuaPuluhBukanJanggalKarenaDiBawahSetengah() {
        val ids = many("j2me:g", 20)
        assertTrue(MissingScan.suspectSources(ids, ids.drop(5).toSet()).isEmpty())
        assertEquals(setOf("j2me"), MissingScan.suspectSources(ids, ids.drop(10).toSet()))   // tepat setengah, ≥ 5
    }

    @Test fun janggalHanyaBerlakuUntukSumberYangBersangkutan() {
        val ids = many("j2me:g", 8) + many("app:p", 8)
        val present = many("app:p", 8)                     // semua J2ME hilang, semua aplikasi ada
        assertEquals(setOf("j2me"), MissingScan.suspectSources(ids, present))
    }

    @Test fun janggalMemutusRantaiDanMencegahPenghapusanWalauSudahLewatTenggat() {
        val ids = many("emu:nes:g", 10)
        val st = ids.associateWith { MissingState(30 * day, 0L, true, day) }   // semuanya sudah layak dihapus
        val r = run(ids, emptySet(), healthyAll, st, 100 * day)
        assertTrue(r.delete.isEmpty())
    }

    @Test fun penghapusanNormalSatuGameTidakTerhalangPengaman() {
        val ids = many("app:p", 30)
        val st = mapOf("app:p1" to MissingState(30 * day, 0L, true, day))
        val r = run(ids, ids - "app:p1", healthyAll, st, 100 * day)
        assertEquals(setOf("app:p1"), r.delete)
    }

    // ---- sisa data (tenggat lebih pendek) ----
    @Test fun sisaDataDibersihkanSetelahTujuhHariSehat() {
        var st = mapOf("app:a" to OrphanState(0L, 0L))
        var purged = emptySet<String>()
        for (d in 1..8) {
            val r = MissingScan.processOrphans(st, emptySet(), healthyAll, emptySet(), d * day)
            st = r.states; purged = purged + r.purge
        }
        assertEquals(setOf("app:a"), purged)
        assertTrue(st.isEmpty())
    }

    @Test fun sisaDataBatalBilaGameDipasangUlang() {
        val r = MissingScan.processOrphans(mapOf("app:a" to OrphanState(3 * day, 0L)), setOf("app:a"), healthyAll, emptySet(), 4 * day)
        assertTrue(r.states.isEmpty() && r.purge.isEmpty())
    }

    @Test fun sisaDataTidakDihitungSaatSumberTidakSehatAtauJanggal() {
        val st = mapOf("j2me:a" to OrphanState(6 * day, 0L))
        assertTrue(MissingScan.processOrphans(st, emptySet(), mapOf("j2me" to false), emptySet(), 50 * day).purge.isEmpty())
        val janggal = MissingScan.processOrphans(st, emptySet(), healthyAll, setOf("j2me"), 50 * day)
        assertTrue(janggal.purge.isEmpty() && janggal.states.getValue("j2me:a").lastCheckMs == null)
    }
}
