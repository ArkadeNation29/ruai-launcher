package dev.nat.hub.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultSessionTest {
    private val idle = 5 * 60_000L
    private val grace = 90_000L

    @Test fun terkunciSampaiDibuka() {
        val s = VaultSession(idle, grace)
        assertFalse(s.isOpen(0))
        s.unlock(0)
        assertTrue(s.isOpen(1))
    }

    @Test fun terkunciSetelahIdleLimaMenit() {
        val s = VaultSession(idle, grace)
        s.unlock(0)
        assertTrue(s.isOpen(idle))
        assertFalse(s.isOpen(idle + 1))
    }

    @Test fun aktivitasMengulangHitunganIdle() {
        val s = VaultSession(idle, grace)
        s.unlock(0)
        s.touch(4 * 60_000L)   // gulir di menit ke-4
        assertTrue(s.isOpen(8 * 60_000L))   // 4 menit sejak aktivitas terakhir
        assertFalse(s.isOpen(9 * 60_000L + 1))
    }

    @Test fun aktivitasSetelahKedaluwarsaTidakMembukaLagi() {
        val s = VaultSession(idle, grace)
        s.unlock(0)
        s.touch(idle + 5_000L)
        assertFalse(s.isOpen(idle + 6_000L))
    }

    @Test fun layarMatiMengunci() {
        val s = VaultSession(idle, grace)
        s.unlock(0); s.screenOff()
        assertFalse(s.isOpen(1))
    }

    @Test fun keLatarSebentarTetapTerbuka() {
        val s = VaultSession(idle, grace)
        s.unlock(0)
        s.toBackground(10_000L)
        s.toForeground(10_000L + grace)   // tepat di batas masa tenggang
        assertTrue(s.isOpen(10_000L + grace + 1))
    }

    @Test fun keLatarLamaMengunci() {
        val s = VaultSession(idle, grace)
        s.unlock(0)
        s.toBackground(10_000L)
        s.toForeground(10_000L + grace + 1)
        assertFalse(s.isOpen(10_000L + grace + 2))
    }

    @Test fun idleTidakDihitungSelamaDiLatarTapiMasaTenggangBerlaku() {
        val s = VaultSession(idle, grace)
        s.unlock(0)
        s.toBackground(1_000L)
        assertTrue(s.isOpen(idle + 50_000L))   // masih di latar: belum dinilai idle
    }

    @Test fun kembaliDariLatarMengulangIdle() {
        val s = VaultSession(idle, grace)
        s.unlock(0)
        s.toBackground(200_000L)
        s.toForeground(230_000L)
        assertTrue(s.isOpen(230_000L + idle))
        assertFalse(s.isOpen(230_000L + idle + 1))
    }

    @Test fun kunciManualMenutup() {
        val s = VaultSession(idle, grace)
        s.unlock(0); s.lock()
        assertFalse(s.isOpen(1))
    }
}
