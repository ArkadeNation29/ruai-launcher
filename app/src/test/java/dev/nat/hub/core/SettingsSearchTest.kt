package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    private val rows = listOf(
        SearchEntry("view", "Tampilan", "Urutan, tata letak, dan orientasi", "sortir grid daftar putar"),
        SearchEntry("manage", "Kelola game", "Tampilkan atau sembunyikan game", "hide sembunyi"),
        SearchEntry("detect", "Deteksi game", "Pindai ulang perangkat ini", "scan segarkan"),
        SearchEntry("missing", "Game hilang", "2 game hilang", "terhapus peringatan"),
        SearchEntry("version", "Versi", "1.0", "build tentang"),
    )

    private fun keys(q: String) = SettingsSearch.filter(rows, q).map { it.key }

    @Test fun kueriKosongMengembalikanSemuaDenganUrutanAsli() {
        assertEquals(rows.map { it.key }, keys("")); assertEquals(rows.map { it.key }, keys("   "))
    }

    @Test fun tidakMembedakanHurufBesarKecil() {
        assertEquals(listOf("version"), keys("VERSI"))
    }

    @Test fun cocokDiJudulDeskripsiDanKataKunci() {
        assertEquals(listOf("detect"), keys("pindai"))        // deskripsi
        assertEquals(listOf("manage"), keys("sembunyi"))      // kata kunci
        assertEquals(listOf("view"), keys("orientasi"))
    }

    @Test fun semuaKataHarusCocok() {
        assertEquals(listOf("manage"), keys("kelola sembunyi"))
        assertTrue(keys("kelola versi").isEmpty())
    }

    @Test fun seriMengikutiUrutanAsliDanYangTidakCocokDibuang() {
        // "game": Kelola game, Deteksi game, Game hilang sama-sama kena di judul (awal kata) -> urutan asli; lainnya tidak ikut
        assertEquals(listOf("manage", "detect", "missing"), keys("game"))
    }

    @Test fun judulMengalahkanDeskripsi() {
        val e = listOf(SearchEntry("desk", "Lain", "mengatur cadangan"), SearchEntry("judul", "Cadangan", "x"))
        assertEquals(listOf("judul", "desk"), SettingsSearch.filter(e, "cadangan").map { it.key })
    }

    @Test fun awalKataLebihTinggiDariTengahKata() {
        val e = listOf(SearchEntry("a", "Bahasa", "x"), SearchEntry("b", "Sasa", "x"), SearchEntry("c", "Asa baru", "x"))
        assertEquals(listOf("c", "a", "b"), SettingsSearch.filter(e, "asa").map { it.key })
    }

    @Test fun tidakAdaYangCocok() {
        assertTrue(keys("zzz").isEmpty())
    }
}
