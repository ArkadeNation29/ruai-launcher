package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SafeLoadTest {
    @Test fun berhasilMengembalikanHasil() {
        assertEquals("flex", SafeLoad.orFallback("sistem") { "flex" })
    }

    @Test fun nullJatuhKeFallback() {
        assertEquals("sistem", SafeLoad.orFallback("sistem") { null })
    }

    @Test fun exceptionJatuhKeFallbackDanDilaporkanSekali() {
        var calls = 0
        var seen: Exception? = null
        val boom = IllegalStateException("font hilang")
        val out = SafeLoad.orFallback("sistem", onError = { calls++; seen = it }) { throw boom }
        assertEquals("sistem", out)
        assertEquals(1, calls)
        assertEquals(boom, seen)
    }

    @Test fun laporanErrorYangMelemparTidakMerusakFallback() {
        val out = SafeLoad.orFallback("sistem", onError = { throw RuntimeException("log rusak") }) { throw RuntimeException("x") }
        assertEquals("sistem", out)
    }

    @Test fun pemuatTidakDipanggilLebihDariSekali() {
        var n = 0
        SafeLoad.orFallback("a") { n++; "b" }
        assertEquals(1, n)
    }
}
