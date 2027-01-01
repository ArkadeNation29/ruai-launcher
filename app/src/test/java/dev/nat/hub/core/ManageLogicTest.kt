package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManageLogicTest {
    private fun item(id: String, t: Tracking = Tracking.TRACKED, pending: Boolean = false, group: Int = 0, title: String = id) =
        ManageItem(id, title, t, pending, group)

    @Test fun penandaMengikutiStatus() {
        assertNull(ManageLogic.badge(Tracking.TRACKED, false))
        assertEquals(ManageBadge.IGNORED, ManageLogic.badge(Tracking.IGNORED, false))
        assertEquals(ManageBadge.REMOVED, ManageLogic.badge(Tracking.REMOVED, false))
        assertEquals(ManageBadge.NEW, ManageLogic.badge(Tracking.REMOVED, true))
    }

    @Test fun menungguPersetujuanBukanDikeluarkan() {
        val list = listOf(item("a", Tracking.REMOVED, pending = true), item("b", Tracking.REMOVED))
        assertEquals(listOf("a"), ManageLogic.apply(list, ManageFilter.NEW, "").map { it.id })
        assertEquals(listOf("b"), ManageLogic.apply(list, ManageFilter.REMOVED, "").map { it.id })
    }

    @Test fun saringanSemuaMemuatSemua() {
        val list = listOf(item("a"), item("b", Tracking.IGNORED), item("c", Tracking.REMOVED))
        assertEquals(3, ManageLogic.apply(list, ManageFilter.ALL, "").size)
        assertEquals(listOf("b"), ManageLogic.apply(list, ManageFilter.IGNORED, "").map { it.id })
    }

    @Test fun pencarianTanpaPeduliHurufBesar() {
        val list = listOf(item("1", title = "Pathos"), item("2", title = "Lumi Master"))
        assertEquals(listOf("2"), ManageLogic.apply(list, ManageFilter.ALL, "  lumi ").map { it.id })
        assertEquals(2, ManageLogic.apply(list, ManageFilter.ALL, "   ").size)
    }

    @Test fun urutanBaruDuluLaluKelompokLaluJudul() {
        val list = listOf(
            item("x", group = 1, title = "Zeta"), item("y", group = 0, title = "beta"),
            item("z", group = 0, title = "Alpha"), item("n", Tracking.REMOVED, pending = true, group = 2, title = "Nol"),
        )
        assertEquals(listOf("n", "z", "y", "x"), ManageLogic.apply(list, ManageFilter.ALL, "").map { it.id })
    }

    @Test fun hitunganPerSaringan() {
        val list = listOf(item("a"), item("b", Tracking.IGNORED), item("c", Tracking.IGNORED), item("d", Tracking.REMOVED, pending = true))
        val c = ManageLogic.counts(list)
        assertEquals(4, c[ManageFilter.ALL]); assertEquals(1, c[ManageFilter.NEW])
        assertEquals(2, c[ManageFilter.IGNORED]); assertEquals(0, c[ManageFilter.REMOVED])
    }

    @Test fun pemilihHanyaAplikasiYangBelumTerdaftar() {
        val list = listOf(
            item("a", title = "Krita"), item("b", Tracking.IGNORED, title = "Ibis"),
            item("c", Tracking.REMOVED, title = "Snapseed"), item("d", Tracking.REMOVED, pending = true, title = "Blender"),
        )
        assertEquals(listOf("d", "c"), ManageLogic.addable(list, "").map { it.id })
        assertEquals(listOf("c"), ManageLogic.addable(list, " snap ").map { it.id })
        assertEquals(0, ManageLogic.addable(list, "krita").size)
    }

    @Test fun aplikasiNonGameBelumDitambahkanTidakAdaDiDaftar() {
        val list = listOf(
            ManageItem("g", "Game", Tracking.TRACKED, false),
            ManageItem("n1", "Krita", Tracking.REMOVED, false, nonGameApp = true),
            ManageItem("n2", "Ibis", Tracking.TRACKED, false, nonGameApp = true),
            ManageItem("n3", "Blender", Tracking.IGNORED, false, nonGameApp = true),
            ManageItem("r", "GameLama", Tracking.REMOVED, false),
        )
        assertEquals(setOf("g", "n2", "n3", "r"), ManageLogic.apply(list, ManageFilter.ALL, "").map { it.id }.toSet())
        assertEquals(4, ManageLogic.apply(list, ManageFilter.ALL, "").size)
        assertEquals(listOf("r"), ManageLogic.apply(list, ManageFilter.REMOVED, "").map { it.id })   // game dikeluarkan tetap tampil
        assertEquals(4, ManageLogic.counts(list)[ManageFilter.ALL]); assertEquals(1, ManageLogic.counts(list)[ManageFilter.REMOVED])
        assertEquals(setOf("n1", "r"), ManageLogic.addable(list, "").map { it.id }.toSet())   // pemilih tetap memuat aplikasi non-game
    }
}
