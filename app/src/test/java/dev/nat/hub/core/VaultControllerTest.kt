package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultControllerTest {
    private val S = ChordDetector.Key.START
    private val E = ChordDetector.Key.SELECT

    private fun withPin(c: VaultController = VaultController(), pin: String = "4821"): Pair<VaultController, String> {
        val code = c.enablePin(pin)
        assertNotNull(code)
        return c to code!!
    }

    @Test fun ketukTigaKaliMembukaBilaPinMati() {
        val c = VaultController()
        assertEquals(VaultController.Entry.NONE, c.onTitleTap(0)); assertEquals(VaultController.Entry.NONE, c.onTitleTap(200))
        assertEquals(VaultController.Entry.OPEN, c.onTitleTap(400))
        assertTrue(c.isOpen(401))
    }

    @Test fun ketukDuaKaliBelumMembuka() {
        val c = VaultController()
        c.onTitleTap(0); c.onTitleTap(100)
        assertFalse(c.isOpen(101))
    }

    @Test fun denganPinKetukTigaMemintaPinDanBelumTerbuka() {
        val (c, _) = withPin()
        c.onTitleTap(0); c.onTitleTap(100)
        assertEquals(VaultController.Entry.NEED_PIN, c.onTitleTap(200))
        assertFalse(c.isOpen(201))
    }

    @Test fun pinBenarMembukaPinSalahTidak() {
        val (c, _) = withPin()
        assertEquals(VaultController.Result.WRONG, c.submitPin("0000", 1_000).result)
        assertFalse(c.isOpen(1_001))
        assertEquals(VaultController.Result.OK, c.submitPin("4821", 2_000).result)
        assertTrue(c.isOpen(2_001))
    }

    @Test fun limaPinSalahMengunciInputTigaPuluhDetik() {
        val (c, _) = withPin()
        for (i in 1..4) assertEquals(VaultController.Result.WRONG, c.submitPin("1111", i * 1_000L).result)
        val fifth = c.submitPin("1111", 5_000)
        assertEquals(VaultController.Result.LOCKED, fifth.result)
        assertTrue(fifth.remainingMs in 1..30_000)
        assertEquals(VaultController.Result.LOCKED, c.submitPin("4821", 6_000).result)   // PIN benar pun ditolak saat terkunci
        assertFalse(c.isOpen(6_001))
        assertEquals(VaultController.Result.OK, c.submitPin("4821", 36_000).result)       // setelah masa kunci
    }

    @Test fun pinBenarMengosongkanHitunganSalah() {
        val (c, _) = withPin()
        c.submitPin("1111", 0); c.submitPin("1111", 1); c.submitPin("4821", 2)
        assertEquals(GateState(), c.gate)
    }

    @Test fun formatPinSalahDitolak() {
        val c = VaultController()
        assertNull(c.enablePin("12")); assertNull(c.enablePin("12ab")); assertNull(c.enablePin("1234567"))
        assertFalse(c.config.pinEnabled)
    }

    @Test fun kodePemulihanMematikanPinDanMembuka() {
        val (c, code) = withPin()
        assertEquals(VaultController.Result.WRONG, c.submitRecovery("AAAAA-AAAAA", 0).result)
        val a = c.submitRecovery(code.lowercase(), 1_000)
        assertEquals(VaultController.Result.OK, a.result)
        assertFalse(c.config.pinEnabled); assertNull(c.config.recovery)
        assertTrue(c.isOpen(1_001))
    }

    @Test fun tanpaPinPemulihanTidakAda() {
        assertEquals(VaultController.Result.WRONG, VaultController().submitRecovery("ABCDE-FGH23", 0).result)
    }

    @Test fun submitPinTanpaPinAktifMembuka() {
        val c = VaultController()
        assertEquals(VaultController.Result.NO_PIN, c.submitPin("1234", 0).result)
        assertTrue(c.isOpen(1))
    }

    @Test fun matikanPinMenghapusPinDanPemulihan() {
        val (c, _) = withPin()
        c.disablePin()
        assertNull(c.config.pin); assertNull(c.config.recovery); assertEquals(GateState(), c.gate)
    }

    @Test fun startSelectLaluUrutanBawaanMembuka() {
        val c = VaultController()
        assertFalse(c.onChordKey(S, true, 0))
        assertTrue(c.onChordKey(E, true, 100))
        assertTrue(c.isListening(110))
        assertEquals(VaultController.PadOutcome(true), c.onPadKey(PadKey.UP, 200))
        assertEquals(VaultController.PadOutcome(true), c.onPadKey(PadKey.X, 500))
        assertEquals(VaultController.PadOutcome(true, VaultController.Entry.OPEN), c.onPadKey(PadKey.B, 800))
        assertTrue(c.isOpen(801)); assertFalse(c.isListening(802))
    }

    @Test fun urutanBenarDenganPinMemintaPin() {
        val (c, _) = withPin()
        c.onChordKey(S, true, 0); c.onChordKey(E, true, 50)
        c.onPadKey(PadKey.UP, 100); c.onPadKey(PadKey.X, 200)
        assertEquals(VaultController.Entry.NEED_PIN, c.onPadKey(PadKey.B, 300).entry)
        assertFalse(c.isOpen(301))
    }

    @Test fun tombolTanpaModeDengarTidakDitelan() {
        val c = VaultController()
        assertEquals(VaultController.PadOutcome(false), c.onPadKey(PadKey.UP, 0))
    }

    @Test fun tombolSalahDitelanLaluModeBerakhir() {
        val c = VaultController()
        c.onChordKey(S, true, 0); c.onChordKey(E, true, 10)
        assertEquals(VaultController.PadOutcome(true), c.onPadKey(PadKey.DOWN, 100))
        assertFalse(c.isListening(101))
        assertEquals(VaultController.PadOutcome(false), c.onPadKey(PadKey.UP, 200))
        assertFalse(c.isOpen(201))
    }

    @Test fun modeDengarKedaluwarsaTanpaTombol() {
        val c = VaultController()
        c.onChordKey(S, true, 0); c.onChordKey(E, true, 10)
        assertFalse(c.isListening(10 + 3_001))
    }

    @Test fun startDilepasMembatalkanKombinasi() {
        val c = VaultController()
        c.onChordKey(S, true, 0); c.onChordKey(S, false, 50)
        assertFalse(c.onChordKey(E, true, 100))
    }

    @Test fun kodeGamepadBisaDiganti() {
        val c = VaultController()
        assertTrue(c.setPadCode(listOf(PadKey.LB, PadKey.RB, PadKey.Y)))
        c.onChordKey(S, true, 0); c.onChordKey(E, true, 10)
        c.onPadKey(PadKey.LB, 100); c.onPadKey(PadKey.RB, 200)
        assertEquals(VaultController.Entry.OPEN, c.onPadKey(PadKey.Y, 300).entry)
    }

    @Test fun kodeGamepadTidakValidDitolak() {
        val c = VaultController()
        assertFalse(c.setPadCode(listOf(PadKey.UP)))
        assertEquals(VaultDefaults.PAD_CODE, c.config.padCode)
    }

    @Test fun jumlahKetukBisaDiganti() {
        val c = VaultController()
        c.setTapCount(5)
        for (i in 0 until 4) assertEquals(VaultController.Entry.NONE, c.onTitleTap(i * 100L))
        assertEquals(VaultController.Entry.OPEN, c.onTitleTap(400))
    }

    @Test fun jumlahKetukDibatasiTigaSampaiTujuh() {
        val c = VaultController()
        c.setTapCount(1); assertEquals(3, c.config.tapCount)
        c.setTapCount(99); assertEquals(7, c.config.tapCount)
    }

    @Test fun konfigurasiDinormalkan() {
        val c = VaultConfig(tapCount = 0, padCode = emptyList(), pin = null, recovery = PinRecord("a", "b")).sanitized()
        assertEquals(3, c.tapCount); assertEquals(VaultDefaults.PAD_CODE, c.padCode); assertNull(c.recovery)
    }

    @Test fun layarMatiMengunciDanTerbukaLagiButuhTrigger() {
        val c = VaultController()
        c.onTitleTap(0); c.onTitleTap(100); c.onTitleTap(200)
        assertTrue(c.isOpen(201))
        c.screenOff()
        assertFalse(c.isOpen(202))
    }

    @Test fun idleLimaMenitMengunci() {
        val c = VaultController()
        c.onTitleTap(0); c.onTitleTap(100); c.onTitleTap(200)
        assertTrue(c.isOpen(200 + 5 * 60_000L))
        assertFalse(c.isOpen(200 + 5 * 60_000L + 1))
    }

    @Test fun aktivitasMenundaIdle() {
        val c = VaultController()
        c.onTitleTap(0); c.onTitleTap(100); c.onTitleTap(200)
        c.touch(4 * 60_000L)
        assertTrue(c.isOpen(8 * 60_000L))
    }

    @Test fun keLatarSebentarTetapTerbuka() {
        val c = VaultController()
        c.onTitleTap(0); c.onTitleTap(100); c.onTitleTap(200)
        c.toBackground(1_000); c.toForeground(1_000 + 90_000)
        assertTrue(c.isOpen(1_000 + 90_001))
    }

    @Test fun keLatarLamaMengunci() {
        val c = VaultController()
        c.onTitleTap(0); c.onTitleTap(100); c.onTitleTap(200)
        c.toBackground(1_000); c.toForeground(1_000 + 90_001)
        assertFalse(c.isOpen(1_000 + 90_002))
    }

    @Test fun triggerSaatSudahTerbukaTetapOpen() {
        val c = VaultController()
        c.onTitleTap(0); c.onTitleTap(100); c.onTitleTap(200)
        c.onTitleTap(1_000); c.onTitleTap(1_100)
        assertEquals(VaultController.Entry.OPEN, c.onTitleTap(1_200))
    }
}
