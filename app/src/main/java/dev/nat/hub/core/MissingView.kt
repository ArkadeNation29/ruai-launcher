package dev.nat.hub.core

/** Satu baris daftar "Game hilang": [days] = hari sehat yang terhitung, [seen] = peringatan pernah benar-benar terlihat. */
data class MissingItem(val id: String, val title: String, val days: Int, val seen: Boolean)

/** S3 tahap 2 — bahan banner dan daftar Game hilang. */
object MissingView {
    private const val DAY = 24L * 60 * 60 * 1000

    /** Entri yang sudah diperingatkan (≥ 14 hari sehat); judul dari catatan, atau nama cadangan dari id; terlama dulu. */
    fun warned(states: Map<String, MissingState>, memos: Map<String, EntryMemo>): List<MissingItem> =
        states.filter { it.value.warned }
            .map { (id, s) -> MissingItem(id, memos[id]?.title ?: MissingNames.fallback(id), (s.missingHealthyMs / DAY).toInt(), s.warningSeenAtMs != null) }
            .sortedWith(compareByDescending<MissingItem> { it.days }.thenBy { it.title.lowercase() }.thenBy { it.id })
}
