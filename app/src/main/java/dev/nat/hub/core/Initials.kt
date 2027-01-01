package dev.nat.hub.core

/** H5 — inisial tile. Kotlin murni. */
object Initials {
    private val CONNECTORS = setOf("of", "the", "a", "an", "and", "dan", "di", "ke", "yang")
    private val VOWELS = setOf('a', 'e', 'i', 'o', 'u')
    private val SPLIT = Regex("[^\\p{L}\\p{N}']+")

    /**
     * - kata sambung dilewati (kalau semua kata adalah kata sambung, tidak ada yang dilewati)
     * - >1 kata: huruf awal dua kata pertama
     * - 1 kata: dua konsonan awal; kurang dari 2 konsonan: dua karakter awal
     * - judul kosong: "?"
     */
    fun of(title: String): String {
        val all = SPLIT.split(title).map { it.trim('\'') }.filter { it.isNotEmpty() }
        if (all.isEmpty()) return "?"
        val words = all.filterNot { it.lowercase() in CONNECTORS }.ifEmpty { all }
        if (words.size > 1) return (first(words[0]).toString() + first(words[1])).uppercase()
        val w = words[0]
        val consonants = w.filter { it.isLetter() && it.lowercaseChar() !in VOWELS }
        val picked = if (consonants.length >= 2) consonants.take(2) else w.filter { it.isLetterOrDigit() }.take(2)
        return picked.uppercase()
    }

    private fun first(word: String): Char = word.first { it.isLetterOrDigit() }
}
