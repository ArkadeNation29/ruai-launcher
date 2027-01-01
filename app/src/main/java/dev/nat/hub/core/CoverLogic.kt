package dev.nat.hub.core

/** F4.3 — status satu baris pada halaman Unduh cover selama/sesudah pencocokan massal. */
enum class CoverRowState { WORKING, FOUND, NOT_FOUND }

enum class CoverFilter { ALL, MISSING, NOT_FOUND }

data class CoverItem(val id: String, val title: String, val hasCover: Boolean, val state: CoverRowState? = null)

/** Logika murni halaman Unduh cover: saringan, pencarian, urutan, dan daftar yang akan diunduh. */
object CoverLogic {
    fun matches(i: CoverItem, f: CoverFilter): Boolean = when (f) {
        CoverFilter.ALL -> true
        CoverFilter.MISSING -> !i.hasCover
        CoverFilter.NOT_FOUND -> i.state == CoverRowState.NOT_FOUND
    }

    /** Yang belum punya cover tampil di atas, lalu urut judul tanpa peduli huruf besar-kecil. */
    fun apply(items: List<CoverItem>, filter: CoverFilter, query: String): List<CoverItem> {
        val q = query.trim()
        return items
            .filter { matches(it, filter) && (q.isEmpty() || it.title.contains(q, ignoreCase = true)) }
            .sortedWith(compareBy<CoverItem> { it.hasCover }.thenBy { it.title.lowercase() })
    }

    fun counts(items: List<CoverItem>): Map<CoverFilter, Int> = CoverFilter.values().associateWith { f -> items.count { matches(it, f) } }

    /** Yang dicoba pada "Unduh yang belum punya cover": semua yang belum punya cover (yang tadinya tidak ditemukan boleh dicoba lagi, mis. setelah platform dikoreksi). */
    fun todo(items: List<CoverItem>): List<CoverItem> = items.filter { !it.hasCover }

    /** Ringkasan setelah selesai: (ditemukan, tidak ditemukan). */
    fun summary(items: List<CoverItem>): Pair<Int, Int> =
        items.count { it.state == CoverRowState.FOUND } to items.count { it.state == CoverRowState.NOT_FOUND }
}
