package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultTriggerTest {
    @Test fun ketukTigaKaliBerurutan() {
        val t = TapTrigger(3, 600)
        assertFalse(t.tap(0)); assertFalse(t.tap(300)); assertTrue(t.tap(600))
    }

    @Test fun ketukLambatMengulangHitungan() {
        val t = TapTrigger(3, 600)
        assertFalse(t.tap(0)); assertFalse(t.tap(300)); assertFalse(t.tap(1_200))   // jeda 900 > 600: mulai lagi dari 1
        assertFalse(t.tap(1_500)); assertTrue(t.tap(1_800))
    }

    @Test fun hitunganMulaiLagiSetelahTrigger() {
        val t = TapTrigger(3, 600)
        t.tap(0); t.tap(100); assertTrue(t.tap(200))
        assertFalse(t.tap(300)); assertFalse(t.tap(400)); assertTrue(t.tap(500))
    }

    @Test fun jumlahKetukBisaDiganti() {
        val t = TapTrigger(5, 600)
        for (i in 0 until 4) assertFalse(t.tap(i * 200L))
        assertTrue(t.tap(800))
    }

    @Test fun startSelectHampirBersamaan() {
        val c = ChordDetector(300)
        assertFalse(c.down(ChordDetector.Key.START, 0))
        assertTrue(c.down(ChordDetector.Key.SELECT, 120))
    }

    @Test fun startSelectTerlaluJauhBukanKombinasi() {
        val c = ChordDetector(300)
        c.down(ChordDetector.Key.SELECT, 0)
        assertFalse(c.down(ChordDetector.Key.START, 500))
    }

    @Test fun kombinasiHanyaSekaliLaluButuhTekanLagi() {
        val c = ChordDetector(300)
        c.down(ChordDetector.Key.START, 0)
        assertTrue(c.down(ChordDetector.Key.SELECT, 50))
        assertFalse(c.down(ChordDetector.Key.START, 100))   // Select sudah dihapus; belum ada pasangan
        c.up(ChordDetector.Key.START); c.up(ChordDetector.Key.SELECT)
        c.down(ChordDetector.Key.SELECT, 1_000)
        assertTrue(c.down(ChordDetector.Key.START, 1_100))
    }

    @Test fun tombolDilepasTidakDihitung() {
        val c = ChordDetector(300)
        c.down(ChordDetector.Key.START, 0); c.up(ChordDetector.Key.START)
        assertFalse(c.down(ChordDetector.Key.SELECT, 100))
    }

    private val code = listOf(PadKey.UP, PadKey.X, PadKey.B)

    @Test fun urutanBenarMembukaDanMengakhiriModeDengar() {
        val l = PadListener(code, 3_000)
        l.begin(0)
        assertEquals(PadListener.Result.PROGRESS, l.key(PadKey.UP, 200))
        assertEquals(PadListener.Result.PROGRESS, l.key(PadKey.X, 500))
        assertEquals(PadListener.Result.MATCH, l.key(PadKey.B, 900))
        assertFalse(l.listening)
    }

    @Test fun tombolSalahKeluarMode() {
        val l = PadListener(code, 3_000)
        l.begin(0)
        l.key(PadKey.UP, 100)
        assertEquals(PadListener.Result.FAIL, l.key(PadKey.DOWN, 200))
        assertFalse(l.listening)
        assertNull(l.key(PadKey.X, 300))   // tidak lagi mendengar: tombol diproses biasa
    }

    @Test fun modeKedaluwarsaBilaJedaTerlaluLama() {
        val l = PadListener(code, 3_000)
        l.begin(0)
        assertEquals(PadListener.Result.PROGRESS, l.key(PadKey.UP, 1_000))
        assertNull(l.key(PadKey.X, 4_500))   // 3.500 sejak tombol terakhir
        assertFalse(l.listening)
    }

    @Test fun tidakMendengarSebelumBegin() {
        val l = PadListener(code)
        assertNull(l.key(PadKey.UP, 0))
        assertFalse(l.isActive(0))
    }

    @Test fun kodeBawaanTigaTombolTanpaStart() {
        assertEquals(listOf(PadKey.UP, PadKey.X, PadKey.B), VaultDefaults.PAD_CODE)
        assertTrue(PadCode.isValid(VaultDefaults.PAD_CODE))
    }

    @Test fun kodeUrutanDisimpanDanDibacaLagi() {
        val c = listOf(PadKey.LB, PadKey.DOWN, PadKey.Y, PadKey.RIGHT)
        assertEquals("LB,DOWN,Y,RIGHT", PadCode.encode(c))
        assertEquals(c, PadCode.decode("LB,DOWN,Y,RIGHT"))
    }

    @Test fun kodeRusakDitolak() {
        assertNull(PadCode.decode(null)); assertNull(PadCode.decode(""))
        assertNull(PadCode.decode("UP,KOTAK,B"))   // tombol tak dikenal
        assertNull(PadCode.decode("UP,B"))         // terlalu pendek
        assertNull(PadCode.decode("UP,UP,UP,UP,UP,UP,UP,UP,UP"))   // terlalu panjang
        assertFalse(PadCode.isValid(emptyList()))
    }
}
