package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultSettingsLogicTest {
    @Test fun pinValidDanSama() {
        assertEquals(PinSetup.Result.OK, PinSetup.check("4821", "4821"))
        assertEquals(PinSetup.Result.OK, PinSetup.check("123456", "123456"))
    }

    @Test fun pinFormatSalahDiutamakanDariBeda() {
        assertEquals(PinSetup.Result.BAD_FORMAT, PinSetup.check("12", "12"))
        assertEquals(PinSetup.Result.BAD_FORMAT, PinSetup.check("12a4", "12a4"))
        assertEquals(PinSetup.Result.BAD_FORMAT, PinSetup.check("", ""))
    }

    @Test fun duaPinBerbeda() {
        assertEquals(PinSetup.Result.MISMATCH, PinSetup.check("4821", "4822"))
        assertEquals(PinSetup.Result.MISMATCH, PinSetup.check("4821", ""))
    }

    @Test fun tambahSampaiBatasDelapan() {
        var c = PadCodeEdit.clear()
        repeat(12) { c = PadCodeEdit.add(c, PadKey.UP) }
        assertEquals(VaultDefaults.CODE_MAX, c.size)
    }

    @Test fun batalkanSatuDanKosongkan() {
        val c = listOf(PadKey.UP, PadKey.X, PadKey.B)
        assertEquals(listOf(PadKey.UP, PadKey.X), PadCodeEdit.undo(c))
        assertEquals(emptyList<PadKey>(), PadCodeEdit.undo(emptyList()))
        assertEquals(emptyList<PadKey>(), PadCodeEdit.clear())
    }

    @Test fun fungsiTidakMengubahDaftarAsli() {
        val c = listOf(PadKey.UP)
        PadCodeEdit.add(c, PadKey.X); PadCodeEdit.undo(c)
        assertEquals(listOf(PadKey.UP), c)
    }

    @Test fun kodeBawaanTampilSebagaiPanahKotakBulat() {
        assertEquals("↑ X □ B ○", PadCodeEdit.describe(VaultDefaults.PAD_CODE))
        assertEquals("—", PadCodeEdit.describe(emptyList()))
    }

    @Test fun setiapTombolPunyaLabelUnik() {
        val labels = PadKey.values().map { PadCodeEdit.label(it) }
        assertEquals(PadKey.values().size, labels.toSet().size)
        assertTrue(labels.none { it.isBlank() })
    }

    @Test fun kodeBuatanBisaDipakaiPengendali() {
        var c = PadCodeEdit.clear()
        for (k in listOf(PadKey.LB, PadKey.RB, PadKey.Y)) c = PadCodeEdit.add(c, k)
        val v = VaultController()
        assertTrue(v.setPadCode(c))
        assertEquals(c, v.config.padCode)
    }
}
