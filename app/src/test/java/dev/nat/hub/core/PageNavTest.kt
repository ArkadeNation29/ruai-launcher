package dev.nat.hub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageNavTest {
    @Test fun tetanggaTanpaMemutar() {
        assertEquals(1, PageNav.target(0, 2, "next", false))
        assertEquals(0, PageNav.target(1, 2, "prev", false))
        assertNull(PageNav.target(0, 2, "prev", false))   // sudah di Home
        assertNull(PageNav.target(1, 2, "next", false))   // sudah di Dashboard
    }

    @Test fun loncatLangsung() {
        assertEquals(1, PageNav.target(0, 2, "page2", false))
        assertEquals(0, PageNav.target(1, 2, "page1", false))
        assertNull(PageNav.target(0, 2, "page1", false))  // sudah di sana
        assertNull(PageNav.target(1, 2, "page2", false))
    }

    @Test fun nonaktifSaatPencarian() {
        for (c in listOf("prev", "next", "page1", "page2")) {
            assertNull(PageNav.target(0, 2, c, true))
            assertNull(PageNav.target(1, 2, c, true))
        }
    }

    @Test fun perintahTidakDikenalDanJumlahHalamanAneh() {
        assertNull(PageNav.target(0, 2, "search", false))
        assertNull(PageNav.target(0, 0, "next", false))
        assertNull(PageNav.target(0, 1, "page2", false))  // hanya satu halaman
    }
}
