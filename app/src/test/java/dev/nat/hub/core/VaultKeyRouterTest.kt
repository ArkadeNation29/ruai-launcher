package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultKeyRouterTest {
    private val C = PadKeyCodes
    private fun router(pin: Boolean = false): Pair<VaultController, VaultKeyRouter> {
        val v = VaultController()
        if (pin) v.enablePin("4821")
        return v to VaultKeyRouter(v)
    }

    private fun VaultKeyRouter.down(code: Int, now: Long) = onKey(code, true, 0, now)
    private fun VaultKeyRouter.up(code: Int, now: Long) = onKey(code, false, 0, now)

    private fun chord(r: VaultKeyRouter, t: Long = 0) {
        r.down(C.BUTTON_START, t)
        assertTrue(r.down(C.BUTTON_SELECT, t + 100).chord)
    }

    @Test fun startSendiriLewatBiasa() {
        val (_, r) = router()
        assertFalse(r.down(C.BUTTON_START, 0).swallow)
        assertFalse(r.up(C.BUTTON_START, 100).swallow)
    }

    @Test fun selectSendiriLewatBiasa() {
        val (_, r) = router()
        assertFalse(r.down(C.BUTTON_SELECT, 0).swallow)
        assertFalse(r.up(C.BUTTON_SELECT, 100).swallow)
    }

    @Test fun startSelectDitelanDanMengaktifkanModeDengar() {
        val (v, r) = router()
        r.down(C.BUTTON_START, 0)
        val o = r.down(C.BUTTON_SELECT, 100)
        assertTrue(o.chord && o.swallow)
        assertTrue(v.isListening(110))
    }

    @Test fun kodeBawaanMembukaDanSemuaUpDitelan() {
        val (v, r) = router()
        chord(r)
        assertTrue(r.down(C.DPAD_UP, 300).swallow); assertTrue(r.up(C.DPAD_UP, 350).swallow)
        assertTrue(r.down(C.BUTTON_X, 500).swallow); assertTrue(r.up(C.BUTTON_X, 550).swallow)
        val last = r.down(C.BUTTON_B, 800)
        assertEquals(VaultController.Entry.OPEN, last.entry)
        assertTrue(v.isOpen(801))
        // UP dari B (yang biasanya jadi Kembali) harus tertelan walau mode dengar sudah selesai
        assertTrue(r.up(C.BUTTON_B, 850).swallow)
        // dan sesudahnya B bekerja seperti biasa lagi
        assertFalse(r.down(C.BUTTON_B, 2_000).swallow)
    }

    @Test fun upStartDanSelectSetelahKombinasiTertelan() {
        val (_, r) = router()
        chord(r)
        assertTrue(r.up(C.BUTTON_START, 400).swallow)
        assertTrue(r.up(C.BUTTON_SELECT, 420).swallow)
        assertFalse(r.down(C.BUTTON_START, 5_000).swallow)   // normal lagi
    }

    @Test fun tahanLamaSetelahKombinasiTetapTertelanSampaiDilepas() {
        val (_, r) = router()
        chord(r)
        assertTrue(r.onKey(C.BUTTON_START, true, 3, 10_000).swallow)   // ulang tahan
        assertTrue(r.up(C.BUTTON_START, 12_000).swallow)
    }

    @Test fun denganPinKodeBenarMemintaPin() {
        val (v, r) = router(pin = true)
        chord(r)
        r.down(C.DPAD_UP, 300); r.down(C.BUTTON_X, 500)
        assertEquals(VaultController.Entry.NEED_PIN, r.down(C.BUTTON_B, 700).entry)
        assertFalse(v.isOpen(701))
    }

    @Test fun tombolSalahDitelanDanModeBerakhir() {
        val (v, r) = router()
        chord(r)
        assertTrue(r.down(C.DPAD_DOWN, 300).swallow)
        assertFalse(v.isListening(301))
        assertTrue(r.up(C.DPAD_DOWN, 350).swallow)
        assertFalse(r.down(C.DPAD_UP, 400).swallow)   // normal lagi
    }

    @Test fun tombolDiLuarDaftarMembatalkanModeDengar() {
        val (v, r) = router()
        chord(r)
        assertTrue(r.down(104, 300).swallow)   // L2
        assertFalse(v.isListening(301))
    }

    @Test fun tombolBiasaTanpaModeDengarLewat() {
        val (_, r) = router()
        for (c in listOf(C.BUTTON_A, C.BUTTON_B, C.BUTTON_X, C.BUTTON_Y, C.DPAD_UP, C.BUTTON_L1)) {
            assertFalse(r.down(c, 0).swallow); assertFalse(r.up(c, 10).swallow)
        }
    }

    @Test fun modeDengarKedaluwarsaLaluTombolNormal() {
        val (_, r) = router()
        chord(r)
        assertFalse(r.down(C.BUTTON_A, 100 + 3_500).swallow)
    }

    @Test fun penandaTertelanKedaluwarsaBilaUpTidakPernahDatang() {
        val (_, r) = router()
        chord(r)
        assertFalse(r.up(C.BUTTON_START, 100 + VaultKeyRouter.HOLD_EXPIRY_MS + 1).swallow)
    }

    @Test fun resetMelepasSemuaPenanda() {
        val (_, r) = router()
        chord(r)
        r.reset()
        assertFalse(r.up(C.BUTTON_START, 5_000).swallow)   // mode dengar sudah kedaluwarsa dan penanda dilepas
    }

    @Test fun kodeKustomBekerja() {
        val (v, r) = router()
        v.setPadCode(listOf(PadKey.LB, PadKey.RB, PadKey.Y))
        chord(r)
        r.down(C.BUTTON_L1, 300); r.down(C.BUTTON_R1, 400)
        assertEquals(VaultController.Entry.OPEN, r.down(C.BUTTON_Y, 500).entry)
    }

    @Test fun pemetaanKodeAndroid() {
        assertEquals(PadKey.UP, C.toPadKey(19)); assertEquals(PadKey.X, C.toPadKey(99)); assertEquals(PadKey.B, C.toPadKey(97))
        assertNull(C.toPadKey(108)); assertNull(C.toPadKey(109)); assertNull(C.toPadKey(104))
    }
}
