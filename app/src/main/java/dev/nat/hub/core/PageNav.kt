package dev.nat.hub.core

/** N2 — pemilih halaman tujuan untuk pintasan (LB/RB, Q/E, Ctrl+1/2). Kotlin murni. */
object PageNav {
    /**
     * Halaman tujuan untuk perintah [cmd], atau null bila tidak ada perpindahan.
     * "prev"/"next" = tetangga (tanpa memutar), "page1"/"page2" = loncat langsung.
     * Nonaktif saat pencarian ([searching]); dialog dan menu punya jendela sendiri sehingga tidak menerima pintasan ini.
     */
    fun target(current: Int, count: Int, cmd: String, searching: Boolean): Int? {
        if (searching || count <= 0) return null
        val t = when (cmd) {
            "prev" -> current - 1
            "next" -> current + 1
            "page1" -> 0
            "page2" -> 1
            else -> return null
        }
        return if (t in 0 until count && t != current) t else null
    }
}
