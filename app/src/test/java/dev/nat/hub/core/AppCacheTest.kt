package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCacheTest {
    private fun e(pkg: String, label: String = "L-$pkg", added: Long = 1000L, fp: String = "/data/app/$pkg-A/base.apk") =
        AppEntry(pkg, label, added, fp)

    @Test fun bolakBalikDenganLabelAneh() {
        val list = listOf(
            e("a.b", "Mobile Legends: Bang Bang"),
            e("c.d", "Tab\tdan baris\nbaru \\ backslash\r"),
            e("e.f", "日本語 🎮 émoji"),
            e("g.h", ""),
        )
        val d = AppCacheCodec.decode(AppCacheCodec.encode("id-ID", list))!!
        assertEquals("id-ID", d.locale)
        assertEquals(list.map { it.pkg }, d.entries.keys.toList())
        for (x in list) assertEquals(x, d.entries.getValue(x.pkg))
    }

    @Test fun headerSalahAtauKosongNull() {
        assertNull(AppCacheCodec.decode(null))
        assertNull(AppCacheCodec.decode(""))
        assertNull(AppCacheCodec.decode("bukan cache\n"))
        assertNull(AppCacheCodec.decode("gamerack-appcache-v2\tid\n"))
    }

    @Test fun barisRusakDilewatiYangLainTetapAda() {
        val text = AppCacheCodec.encode("en-US", listOf(e("ok.one"), e("ok.two"))) + "rusak tanpa tab\n" + "x\ty\tbukan-angka\tz\n"
        val d = AppCacheCodec.decode(text)!!
        assertEquals(setOf("ok.one", "ok.two"), d.entries.keys)
    }

    @Test fun cacheKosongTetapValid() {
        val d = AppCacheCodec.decode(AppCacheCodec.encode("en", emptyList()))!!
        assertTrue(d.entries.isEmpty())
    }

    @Test fun cacheDipakaiBilaSidikJariSama() {
        val cached = mapOf("a" to e("a"), "b" to e("b"))
        val plan = AppCachePlan.split(mapOf("a" to "/data/app/a-A/base.apk", "b" to "/data/app/b-A/base.apk"), cached)
        assertEquals(2, plan.reuse.size)
        assertTrue(plan.compute.isEmpty())
        assertFalse(AppCachePlan.isDirty(mapOf("a" to "/data/app/a-A/base.apk", "b" to "/data/app/b-A/base.apk"), plan, cached))
    }

    @Test fun appDiperbaruiSidikJariBerubahDihitungUlang() {
        val cached = mapOf("a" to e("a"))
        val cur = mapOf("a" to "/data/app/a-BARU/base.apk")
        val plan = AppCachePlan.split(cur, cached)
        assertEquals(listOf("a"), plan.compute)
        assertTrue(AppCachePlan.isDirty(cur, plan, cached))
    }

    @Test fun appBaruDihitungDanDihapusMembuatCacheKotor() {
        val cached = mapOf("lama" to e("lama"))
        val cur = mapOf("baru" to "/data/app/baru-A/base.apk")
        val plan = AppCachePlan.split(cur, cached)
        assertEquals(listOf("baru"), plan.compute)
        assertTrue(AppCachePlan.isDirty(cur, plan, cached))
        // hanya penghapusan
        val plan2 = AppCachePlan.split(emptyMap(), cached)
        assertTrue(AppCachePlan.isDirty(emptyMap(), plan2, cached))
    }

    @Test fun sidikJariKosongTidakPernahDipercaya() {
        val cached = mapOf("a" to e("a", fp = ""))
        val plan = AppCachePlan.split(mapOf("a" to ""), cached)
        assertEquals(listOf("a"), plan.compute)
    }

    @Test fun namaThumbnailStabilDanBerubahBilaLokasiBerubah() {
        val a = DiskThumb.fileName("com.mobile.legends", "/data/app/~~x/com.mobile.legends-AAA/base.apk")
        assertEquals(a, DiskThumb.fileName("com.mobile.legends", "/data/app/~~x/com.mobile.legends-AAA/base.apk"))
        assertFalse(a == DiskThumb.fileName("com.mobile.legends", "/data/app/~~x/com.mobile.legends-BBB/base.apk"))
        assertTrue(a.startsWith(DiskThumb.prefix("com.mobile.legends")) && a.endsWith(".webp"))
    }

    @Test fun namaThumbnailAmanDariKarakterAneh() {
        val n = DiskThumb.fileName("a/b\\c:d", "/x")
        assertFalse(n.contains('/') || n.contains('\\') || n.contains(':'))
    }
}
