package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingKeysTest {
    private val keys = listOf(
        "t:app:a", "l:app:a", "hs:app:a", "hub:app:a", "d:20000:app:a", "d:20001:app:a",
        "t:app:ab", "d:20000:app:ab", "ms:app:a", "ut:app:a", "hidden", "pf:app:a", "d:", "d:abc", "t:",
    )

    @Test fun semuaDataTrackingGameDihapus() {
        val r = TrackingKeys.toRemove(keys, setOf("app:a")).toSet()
        assertEquals(setOf("t:app:a", "l:app:a", "hs:app:a", "hub:app:a", "d:20000:app:a", "d:20001:app:a"), r)
    }

    @Test fun cocokHanyaIdPersisTidakIdBerawalanSama() {
        val r = TrackingKeys.toRemove(keys, setOf("app:a"))
        assertTrue("t:app:ab" !in r && "d:20000:app:ab" !in r)
    }

    @Test fun statusManualTagCoverDanPengaturanTidakPernahIkut() {
        val r = TrackingKeys.toRemove(keys, setOf("app:a"))
        assertTrue(listOf("ms:app:a", "ut:app:a", "pf:app:a", "hidden").none { it in r })
    }

    @Test fun idBerisiTitikDuaDiRiwayatHarian() {
        val ks = listOf("d:100:emu:nes:tetris", "d:100:nes:tetris", "t:emu:nes:tetris")
        assertEquals(setOf("d:100:emu:nes:tetris", "t:emu:nes:tetris"), TrackingKeys.toRemove(ks, setOf("emu:nes:tetris")).toSet())
    }

    @Test fun banyakIdSekaligusTermasukVarianJ2me() {
        val ks = listOf("t:j2me:a|v1", "t:j2me:a|v2", "t:j2me:b|v1", "d:5:j2me:a|v2")
        assertEquals(setOf("t:j2me:a|v1", "t:j2me:a|v2", "d:5:j2me:a|v2"), TrackingKeys.toRemove(ks, setOf("j2me:a|v1", "j2me:a|v2")).toSet())
    }

    @Test fun idKosongTidakMenghapusApaPun() {
        assertTrue(TrackingKeys.toRemove(keys, emptySet()).isEmpty())
    }

    @Test fun kunciRusakTidakMenyebabkanGalat() {
        assertTrue(TrackingKeys.toRemove(listOf("d:", "d:abc", "t:", ":", ""), setOf("x")).isEmpty())
    }
}
