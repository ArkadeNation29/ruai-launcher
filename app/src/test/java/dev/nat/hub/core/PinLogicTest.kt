package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinLogicTest {
    @Test fun formatPinEmpatSampaiEnamAngka() {
        assertTrue(PinLogic.isValidFormat("1234")); assertTrue(PinLogic.isValidFormat("123456"))
        assertFalse(PinLogic.isValidFormat("123")); assertFalse(PinLogic.isValidFormat("1234567"))
        assertFalse(PinLogic.isValidFormat("12a4")); assertFalse(PinLogic.isValidFormat(""))
    }

    @Test fun hashBenarMemverifikasiDanSalahDitolak() {
        val salt = PinLogic.newSalt()
        val h = PinLogic.hash("4821", salt)
        assertTrue(PinLogic.verify("4821", salt, h))
        assertFalse(PinLogic.verify("4822", salt, h))
    }

    @Test fun hashTidakMemuatPinDanBergaram() {
        val a = PinLogic.newSalt(); val b = PinLogic.newSalt()
        assertNotEquals(a, b)
        val h = PinLogic.hash("4821", a)
        assertFalse(h.contains("4821"))
        assertEquals(64, h.length)
        assertNotEquals(h, PinLogic.hash("4821", b))   // garam beda = hash beda
        assertEquals(h, PinLogic.hash("4821", a))      // deterministik
    }

    @Test fun kodePemulihanBentukDanAlfabet() {
        val c = RecoveryCode.generate()
        assertEquals(11, c.length)
        assertEquals('-', c[5])
        assertTrue(c.replace("-", "").all { it in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" })
    }

    @Test fun kodePemulihanTidakPeduliHurufBesarAtauTandaHubung() {
        val salt = PinLogic.newSalt()
        val code = "ABCDE-FGH23"
        val h = RecoveryCode.hash(code, salt)
        assertTrue(RecoveryCode.verify("abcde fgh23", salt, h))
        assertTrue(RecoveryCode.verify("ABCDEFGH23", salt, h))
        assertFalse(RecoveryCode.verify("ABCDE-FGH24", salt, h))
    }

    @Test fun limaSalahMengunciTigaPuluhDetik() {
        var s = GateState()
        for (i in 1..4) { s = PinGate.after(s, false, i * 1_000L); assertTrue(PinGate.canTry(s, i * 1_000L)) }
        s = PinGate.after(s, false, 5_000L)
        assertFalse(PinGate.canTry(s, 5_001L))
        assertEquals(30_000L - 1L, PinGate.remainingMs(s, 5_001L))
        assertTrue(PinGate.canTry(s, 35_000L))
    }

    @Test fun benarMengosongkanHitungan() {
        var s = GateState()
        s = PinGate.after(s, false, 0); s = PinGate.after(s, false, 1)
        s = PinGate.after(s, true, 2)
        assertEquals(GateState(), s)
    }

    @Test fun setelahKunciBerakhirHitunganMulaiLagi() {
        var s = GateState()
        for (i in 1..5) s = PinGate.after(s, false, 0)
        s = PinGate.after(s, false, 40_000L)
        assertTrue(PinGate.canTry(s, 40_001L))
        assertEquals(1, s.fails)
    }
}
