package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapePickerTest {
    @Test fun hashFnv1aNilaiBaku() {
        assertEquals(2166136261L, ShapePicker.hash(""))
        assertEquals(0xE40C292CL, ShapePicker.hash("a"))
    }

    @Test fun deterministik() {
        val s = listOf("app:a", "app:b", "emu:x:y", "j2me:t|v")
        assertEquals(ShapePicker.pick(s), ShapePicker.pick(s))
        assertEquals(ShapePicker.pickOne("app:a"), ShapePicker.pickOne("app:a"))
    }

    @Test fun empatSeedTanpaBentukKembar() {
        val out = ShapePicker.pick(listOf("app:a", "app:b", "app:c", "app:d"))
        assertEquals(4, out.toSet().size)
    }

    @Test fun seedSamaMendapatBentukBerbedaDalamSatuDaftar() {
        val out = ShapePicker.pick(listOf("app:a", "app:a", "app:a", "app:a"))
        assertEquals(4, out.toSet().size)
    }

    @Test fun sebelasSeedMemakaiSemuaBentuk() {
        val out = ShapePicker.pick((1..11).map { "id$it" })
        assertEquals(ShapeId.values().size, out.toSet().size)
    }

    @Test fun lebihDariJumlahBentukMemulaiPutaranBaru() {
        val out = ShapePicker.pick((1..12).map { "id$it" })
        assertEquals(12, out.size)
        assertEquals(ShapeId.values().size, out.take(11).toSet().size)
    }

    @Test fun kosongKosong() {
        assertTrue(ShapePicker.pick(emptyList()).isEmpty())
    }

    @Test fun pickOneSelaluDalamRentang() {
        for (i in 0 until 200) assertTrue(ShapeId.values().contains(ShapePicker.pickOne("game-$i")))
    }

    @Test fun seedBerbedaMenyebar() {
        val distinct = (0 until 50).map { ShapePicker.pickOne("app:pkg.$it") }.toSet().size
        assertTrue("hanya $distinct bentuk dari 50 seed", distinct >= 6)
        assertNotEquals(1, distinct)
    }
}
