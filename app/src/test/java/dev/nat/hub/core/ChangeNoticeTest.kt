package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangeNoticeTest {
    private val a = "/storage/emulated/0/Games/PSP"
    private val b = "/storage/emulated/0/Games/GameCube"

    @Test fun kunciTidakBergantungUrutan() {
        assertEquals(ChangeNotice.key(listOf(a, b)), ChangeNotice.key(listOf(b, a)))
    }

    @Test fun tampilBilaAdaPerubahan() {
        assertTrue(ChangeNotice.visible(listOf(a), null, scanning = false))
    }

    @Test fun tidakTampilBilaKosongAtauSedangMemindai() {
        assertFalse(ChangeNotice.visible(emptyList(), null, false))
        assertFalse(ChangeNotice.visible(listOf(a), null, scanning = true))
    }

    @Test fun yangDitutupTidakMunculLagiSelamaDaftarSama() {
        val k = ChangeNotice.key(listOf(a, b))
        assertFalse(ChangeNotice.visible(listOf(b, a), k, false))
    }

    @Test fun daftarBerbedaMunculLagiWalauSudahDitutup() {
        val k = ChangeNotice.key(listOf(a))
        assertTrue(ChangeNotice.visible(listOf(a, b), k, false))
    }

    @Test fun namaPendek() {
        assertEquals("Games/PSP", ChangeNotice.shortName("/storage/emulated/0/Games/PSP"))
        assertEquals("Games", ChangeNotice.shortName("/storage/emulated/0/Games/"))
        assertEquals("Games/x", ChangeNotice.shortName("/sdcard/Games/x"))
        assertEquals("1234-ABCD/Games", ChangeNotice.shortName("/storage/1234-ABCD/Games"))
        assertEquals("/data/lain", ChangeNotice.shortName("/data/lain"))
        assertEquals("/", ChangeNotice.shortName("/"))
    }

    @Test fun ringkasanMembatasiDanMenghitungSisa() {
        val dirs = (1..11).map { "/storage/emulated/0/Games/f%02d".format(it) }
        val s = ChangeNotice.summary(dirs, 8)
        assertEquals(8, s.names.size); assertEquals(3, s.more)
        assertEquals("Games/f01", s.names.first())
    }

    @Test fun ringkasanTanpaSisaBilaCukup() {
        val s = ChangeNotice.summary(listOf(b, a))
        assertEquals(listOf("Games/GameCube", "Games/PSP"), s.names); assertEquals(0, s.more)
    }
}
