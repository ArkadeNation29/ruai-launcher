package dev.nat.hub.core

/** Satu baris pengaturan untuk pencarian: teks yang sudah dalam bahasa aktif, plus kata kunci (sinonim). */
data class SearchEntry(val key: String, val title: String, val subtitle: String, val keywords: String = "")

/**
 * F4 — pencarian pengaturan: semua kata pada kueri harus ada di judul, deskripsi, atau kata kunci (tanpa membedakan huruf besar/kecil).
 * Urutan hasil: kecocokan di judul lebih dulu (awal kata paling atas), lalu deskripsi/kata kunci; seri mengikuti urutan asli.
 */
object SettingsSearch {
    private fun tokens(q: String): List<String> = q.lowercase().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    private fun score(e: SearchEntry, tokens: List<String>): Int? {
        val title = e.title.lowercase()
        val sub = e.subtitle.lowercase()
        val kw = e.keywords.lowercase()
        var total = 0
        for (t in tokens) {
            val s = when {
                title.split(Regex("\\W+")).any { it.startsWith(t) } -> 4
                title.contains(t) -> 3
                sub.contains(t) -> 2
                kw.contains(t) -> 1
                else -> return null
            }
            total += s
        }
        return total
    }

    fun filter(entries: List<SearchEntry>, query: String): List<SearchEntry> {
        val t = tokens(query)
        if (t.isEmpty()) return entries
        return entries.withIndex()
            .mapNotNull { (i, e) -> score(e, t)?.let { Triple(it, i, e) } }
            .sortedWith(compareByDescending<Triple<Int, Int, SearchEntry>> { it.first }.thenBy { it.second })
            .map { it.third }
    }
}
