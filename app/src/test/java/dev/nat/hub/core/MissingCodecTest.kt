package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MissingCodecTest {
    @Test fun statusBolakBalik() {
        for (s in listOf(MissingState(), MissingState(5L, 7L, false, null), MissingState(1_000_000_000_000L, null, true, 9L), MissingState(0L, 1L, true, 2L)))
            assertEquals(s, MissingCodec.decode(MissingCodec.encode(s)))
    }

    @Test fun rusakMenjadiNullBukanGalat() {
        for (bad in listOf("", "1|2|3", "x|1|1|1", "-5||0|", "1|abc|0|", "1||2|", "1||1|zz", "1|2|3|4|5"))
            assertTrue("'$bad'", MissingCodec.decode(bad) == null)
    }

    @Test fun memoEntriBolakBalikTermasukJudulBerisiTandaBaca() {
        val m = EntryMemo("Tom | & Jerry: 'Spy'", listOf("emu:nes:a/b.nes", "emu:nes:c|d"))
        assertEquals(m, EntryMemo.decode(m.encode()))
        assertEquals(EntryMemo("X", listOf("app:x")), EntryMemo.decode(EntryMemo("X", listOf("app:x")).encode()))
    }

    @Test fun memoRusakNull() {
        assertNull(EntryMemo.decode("")); assertNull(EntryMemo.decode("hanya-judul")); assertNull(EntryMemo.decode("J\u001F"))
    }
}
