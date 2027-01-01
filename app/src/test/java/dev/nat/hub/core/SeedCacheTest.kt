package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedCacheTest {
    private val f1 = Fingerprint(1000L, 50L)
    private val f2 = Fingerprint(2000L, 50L)

    @Test fun prioritasCoverLogoIkon() {
        assertEquals(SeedSource.COVER, SeedSelect.choose(f1, f2, f2)!!.source)
        assertEquals(SeedSource.LOGO, SeedSelect.choose(null, f2, f1)!!.source)
        assertEquals(SeedSource.ICON, SeedSelect.choose(null, null, f1)!!.source)
        assertNull(SeedSelect.choose(null, null, null))
    }

    @Test fun kunciBerubahBilaSumberAtauSidikJariBerubah() {
        val k1 = SeedRef(SeedSource.COVER, f1).key
        assertFalse(k1 == SeedRef(SeedSource.COVER, f2).key)
        assertFalse(k1 == SeedRef(SeedSource.ICON, f1).key)
        assertEquals(k1, SeedRef(SeedSource.COVER, f1).key)
    }

    @Test fun encodeDecodeBolakBalik() {
        val c = CachedSeed("cover:1000:50", 0xE0B030)
        assertEquals(c, SeedCache.decode(SeedCache.encode(c)))
        val n = CachedSeed("none", null)
        assertEquals(n, SeedCache.decode(SeedCache.encode(n)))
        assertEquals("cover:1000:50|E0B030", SeedCache.encode(c))
        assertEquals("none|-", SeedCache.encode(n))
    }

    @Test fun seedDenganAlphaDipotongKe24Bit() {
        assertEquals("none|E0B030", SeedCache.encode(CachedSeed("none", 0xFFE0B030.toInt())))
    }

    @Test fun decodeRusakNull() {
        assertNull(SeedCache.decode(null))
        assertNull(SeedCache.decode(""))
        assertNull(SeedCache.decode("tanpa-pemisah"))
        assertNull(SeedCache.decode("|E0B030"))
        assertNull(SeedCache.decode("cover:1:2|XYZ123"))
        assertNull(SeedCache.decode("cover:1:2|E0B03"))
    }

    @Test fun kesegaran() {
        val ref = SeedRef(SeedSource.COVER, f1)
        val stored = CachedSeed(ref.key, 0x112233)
        assertTrue(SeedCache.isFresh(stored, ref))
        assertFalse(SeedCache.isFresh(stored, SeedRef(SeedSource.COVER, f2)))   // cover diganti
        assertFalse(SeedCache.isFresh(stored, null))                             // cover dihapus, tak ada sumber
        assertFalse(SeedCache.isFresh(stored, SeedRef(SeedSource.ICON, f1)))     // sumber lain
    }

    @Test fun tanpaSumberDanHasilNoneSegar() {
        assertTrue(SeedCache.isFresh(CachedSeed(SeedCache.NONE_KEY, null), null))
        assertFalse(SeedCache.isFresh(CachedSeed(SeedCache.NONE_KEY, null), SeedRef(SeedSource.ICON, f1)))
    }
}
