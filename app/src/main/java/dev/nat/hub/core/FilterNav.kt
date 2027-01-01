package dev.nat.hub.core

/** Bantuan untuk filter My Collection (H3): hitung pilihan, pintasan LB/RB, dan pembersihan pilihan yang sudah tidak ada. Kotlin murni. */
object FilterNav {
    fun count(sel: Selection): Int = sel.platforms.size + (if (sel.includeUntagged) 1 else 0) + sel.tags.size

    /** Opsi yang diputar LB/RB: Semua, tiap platform (tunggal), lalu "Belum ditag" bila ada. */
    fun options(platforms: List<String>, hasUntagged: Boolean): List<Selection> = buildList {
        add(Selection())
        platforms.forEach { add(Selection(platforms = setOf(it))) }
        if (hasUntagged) add(Selection(includeUntagged = true))
    }

    /** Pilihan sekarang tidak ada di [options] (mis. multi-pilih): maju ke "Semua", mundur ke opsi terakhir. */
    fun step(options: List<Selection>, current: Selection, forward: Boolean): Selection {
        if (options.isEmpty()) return current
        val i = options.indexOf(current)
        val next = when {
            i < 0 -> if (forward) 0 else options.lastIndex
            forward -> (i + 1) % options.size
            else -> (i + options.size - 1) % options.size
        }
        return options[next]
    }

    /** Buang pilihan yang opsinya sudah hilang (game dihapus/disembunyikan). Mengembalikan objek yang sama bila tidak berubah. */
    fun sanitize(sel: Selection, platforms: Set<String>, tags: Set<String>, hasUntagged: Boolean): Selection {
        val r = Selection(sel.platforms intersect platforms, sel.includeUntagged && hasUntagged, sel.tags intersect tags)
        return if (r == sel) sel else r
    }
}
