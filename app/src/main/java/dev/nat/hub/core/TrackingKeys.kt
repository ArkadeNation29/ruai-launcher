package dev.nat.hub.core

/**
 * S2 — kunci prefs data tracking milik sebuah game: t:/l:/hs:/hub:<id> dan d:<epochDay>:<id>.
 * Cocok HANYA bila id persis sama. Kunci lain (tag, status manual, cover, pengaturan) tidak pernah ikut terhapus.
 */
object TrackingKeys {
    fun toRemove(keys: Collection<String>, ids: Set<String>): List<String> = keys.filter { owns(it, ids) }

    private fun owns(k: String, ids: Set<String>): Boolean = when {
        k.startsWith("t:") || k.startsWith("l:") -> k.substring(2) in ids
        k.startsWith("hs:") -> k.substring(3) in ids
        k.startsWith("hub:") -> k.substring(4) in ids
        k.startsWith("d:") -> {
            val j = k.indexOf(':', 2)   // "d:<epochDay>:<id>"
            j > 0 && k.substring(j + 1) in ids
        }
        else -> false
    }
}
