package dev.nat.hub.core

/** Subset bentuk M3E untuk podium (D3): kotak membulat, pentagon, cookie 6/7/9/12, soft burst, sunny, flower, puffy, lingkaran. */
enum class ShapeId { ROUNDED_SQUARE, PENTAGON, COOKIE6, COOKIE7, COOKIE9, COOKIE12, SOFT_BURST, SUNNY, FLOWER, PUFFY, CIRCLE }

/**
 * D3 — pemilih bentuk deterministik: seed (id game) → bentuk, tanpa bentuk kembar dalam satu daftar,
 * tanpa makna peringkat. Bila seed lebih banyak dari jumlah bentuk, putaran baru dimulai (bentuk boleh berulang antar putaran).
 */
object ShapePicker {
    /** FNV-1a 32-bit (tanpa tanda, dalam Long) atas byte UTF-8. Stabil lintas proses (beda dengan String.hashCode di versi lain). */
    fun hash(s: String): Long {
        var h = 0x811C9DC5L
        for (b in s.toByteArray(Charsets.UTF_8)) {
            h = h xor (b.toLong() and 0xFFL)
            h = (h * 0x01000193L) and 0xFFFFFFFFL
        }
        return h
    }

    /** Satu bentuk per seed, urut sama dengan [seeds]; bila bentrok maju ke bentuk bebas berikutnya. */
    fun pick(seeds: List<String>): List<ShapeId> {
        val all = ShapeId.values()
        val used = HashSet<ShapeId>()
        return seeds.map { seed ->
            if (used.size == all.size) used.clear()
            var i = (hash(seed) % all.size).toInt()
            while (all[i] in used) i = (i + 1) % all.size
            used += all[i]
            all[i]
        }
    }

    /** Bentuk tunggal untuk satu seed (tanpa jaminan bebas kembar terhadap bentuk lain). */
    fun pickOne(seed: String): ShapeId = ShapeId.values()[(hash(seed) % ShapeId.values().size).toInt()]
}
