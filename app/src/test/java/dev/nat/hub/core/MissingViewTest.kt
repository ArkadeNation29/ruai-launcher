package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MissingViewTest {
    private val day = 24L * 60 * 60 * 1000
    private val memos = mapOf(
        "app:a" to EntryMemo("Alpha", listOf("app:a")), "j2me:b" to EntryMemo("beta", listOf("j2me:b|v1")),
        "emu:nes:c" to EntryMemo("Gamma", listOf("emu:nes:c")),
    )

    @Test fun hanyaYangDiperingatkanDanNamaCadanganBilaTanpaCatatan() {
        val st = mapOf(
            "app:a" to MissingState(15 * day, 1L, true, null),
            "j2me:b" to MissingState(5 * day, 1L, false, null),           // belum 14 hari
            "emu:nes:c" to MissingState(20 * day, 1L, true, 2L),
            "app:tanpa-memo" to MissingState(30 * day, 1L, true, null),    // game tanpa data: tetap tampil, dengan nama cadangan
        )
        val r = MissingView.warned(st, memos)
        assertEquals(listOf("app:tanpa-memo", "emu:nes:c", "app:a"), r.map { it.id })
        assertEquals("tanpa-memo", r.first().title)
    }

    @Test fun hariDanStatusTerlihat() {
        val st = mapOf("app:a" to MissingState(15 * day + 5, 1L, true, null), "emu:nes:c" to MissingState(20 * day, 1L, true, 2L))
        val r = MissingView.warned(st, memos).associateBy { it.id }
        assertEquals(15, r.getValue("app:a").days); assertFalse(r.getValue("app:a").seen)
        assertEquals(20, r.getValue("emu:nes:c").days); assertTrue(r.getValue("emu:nes:c").seen)
    }

    @Test fun urutTerlamaLaluJudul() {
        val st = mapOf("app:a" to MissingState(16 * day, 1L, true, null), "j2me:b" to MissingState(16 * day, 1L, true, null), "emu:nes:c" to MissingState(16 * day, 1L, true, null))
        assertEquals(listOf("Alpha", "beta", "Gamma"), MissingView.warned(st, memos).map { it.title })
    }

    @Test fun kosongKosong() {
        assertTrue(MissingView.warned(emptyMap(), memos).isEmpty())
        assertTrue(MissingView.warned(mapOf("app:a" to MissingState()), memos).isEmpty())
    }
}
