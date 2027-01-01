package dev.nat.hub.core

/** Fakta satu game untuk filter. [platform] null = belum ditag (caller memetakan "-" ke null). */
data class GameFacts(val id: String, val platform: String?, val tags: Set<String>, val status: Status)

/**
 * Pilihan filter. [tags] boleh berisi tag umum dan [Status.key]; gabungan ATAU.
 * [includeUntagged] = grup "Belum ditag" ikut dipilih.
 */
data class Selection(
    val platforms: Set<String> = emptySet(),
    val includeUntagged: Boolean = false,
    val tags: Set<String> = emptySet(),
)

/** [platform] null pada hasil berkelompok = grup "Belum ditag". Pada hasil datar = tanpa judul grup. */
data class Group(val platform: String?, val ids: List<String>)
data class GroupedList(val grouped: Boolean, val groups: List<Group>)

/** H3 — filter dan grup My Collection. Urutan game di dalam grup mengikuti urutan input. */
object GroupFilter {
    fun apply(games: List<GameFacts>, sel: Selection, platformOrder: List<String> = emptyList()): GroupedList {
        val passed = games.filter { g ->
            sel.tags.isEmpty() || (g.tags + g.status.key).any { it in sel.tags }
        }
        if (sel.platforms.isEmpty() && !sel.includeUntagged) {
            return GroupedList(false, if (passed.isEmpty()) emptyList() else listOf(Group(null, passed.map { it.id })))
        }
        fun rank(p: String): Int = platformOrder.indexOf(p).let { if (it < 0) Int.MAX_VALUE else it }
        val groups = sel.platforms
            .sortedWith(compareBy<String> { rank(it) }.thenBy { it })
            .mapNotNull { p ->
                val ids = passed.filter { it.platform == p }.map { it.id }
                if (ids.isEmpty()) null else Group(p, ids)
            }
            .toMutableList()
        if (sel.includeUntagged) {
            val ids = passed.filter { it.platform == null }.map { it.id }
            if (ids.isNotEmpty()) groups += Group(null, ids)
        }
        return GroupedList(true, groups)
    }
}
