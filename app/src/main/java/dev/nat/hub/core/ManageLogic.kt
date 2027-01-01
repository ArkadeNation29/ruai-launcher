package dev.nat.hub.core

/** F4.2 — saringan daftar Kelola game. */
enum class ManageFilter { ALL, NEW, IGNORED, REMOVED }

/** Penanda pada baris Kelola game. Tidak ada penanda = dilacak normal. */
enum class ManageBadge { NEW, IGNORED, REMOVED }

/** Ringkasan satu game untuk daftar: [pending] = baru terdeteksi dan menunggu persetujuan (tidak terdaftar sampai disetujui). */
data class ManageItem(
    val id: String, val title: String, val tracking: Tracking, val pending: Boolean, val group: Int = 0,
    val nonGameApp: Boolean = false,   // aplikasi biasa (bukan kategori game); masuk daftar hanya setelah ditambahkan lewat tombol +
)

/** Logika murni halaman Kelola game: penanda, saringan, pencarian, urutan. */
object ManageLogic {
    /** Menunggu persetujuan = Baru; dikeluarkan yang bukan baru = Dikeluarkan; lalu Diabaikan. */
    fun badge(t: Tracking, pending: Boolean): ManageBadge? = when {
        t == Tracking.REMOVED && pending -> ManageBadge.NEW
        t == Tracking.REMOVED -> ManageBadge.REMOVED
        t == Tracking.IGNORED -> ManageBadge.IGNORED
        else -> null
    }

    /** Tampil di daftar Kelola game: aplikasi non-game yang belum ditambahkan hanya ada di pemilih Tambah aplikasi. */
    fun listable(item: ManageItem): Boolean = !(item.nonGameApp && item.tracking == Tracking.REMOVED)

    fun matches(item: ManageItem, filter: ManageFilter): Boolean {
        val b = badge(item.tracking, item.pending)
        return when (filter) {
            ManageFilter.ALL -> true
            ManageFilter.NEW -> b == ManageBadge.NEW
            ManageFilter.IGNORED -> b == ManageBadge.IGNORED
            ManageFilter.REMOVED -> b == ManageBadge.REMOVED
        }
    }

    /** Saring (filter + pencarian judul, tanpa peduli huruf besar-kecil) lalu urutkan: Baru dulu, lalu [ManageItem.group], lalu judul. */
    fun apply(items: List<ManageItem>, filter: ManageFilter, query: String): List<ManageItem> {
        val q = query.trim()
        return items
            .filter { listable(it) && matches(it, filter) && (q.isEmpty() || it.title.contains(q, ignoreCase = true)) }
            .sortedWith(compareBy<ManageItem> { !it.pending }.thenBy { it.group }.thenBy { it.title.lowercase() })
    }

    /** Jumlah per saringan (untuk label chip); pencarian tidak memengaruhi. */
    fun counts(items: List<ManageItem>): Map<ManageFilter, Int> =
        ManageFilter.values().associateWith { f -> items.count { listable(it) && matches(it, f) } }

    /** Pemilih "Tambah aplikasi": aplikasi yang belum terdaftar (dikeluarkan atau menunggu persetujuan), disaring judul, urut abjad. */
    fun addable(items: List<ManageItem>, query: String): List<ManageItem> {
        val q = query.trim()
        return items.filter { it.tracking == Tracking.REMOVED && (q.isEmpty() || it.title.contains(q, ignoreCase = true)) }
            .sortedBy { it.title.lowercase() }
    }
}
