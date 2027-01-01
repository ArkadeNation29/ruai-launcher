package dev.nat.hub.core

/** Sidik jari berkas: ukuran, waktu ubah, dan hash 64 KB pertama (kosong = belum dihitung). [usable] bila ukurannya diketahui. */
data class Fp(val size: Long, val mtime: Long, val head: String = "") {
    val usable: Boolean get() = size > 0
}

/** Satu varian (berkas ROM atau konfigurasi J2ME) beserta entri induknya. [fp] null = tidak berbasis berkas (mis. daftar ID Lemuroid). */
data class VariantRef(val id: String, val entry: String, val fp: Fp?)

data class RenamePlan(val variantMoves: Map<String, String>, val entryMoves: Map<String, String>)

/** FNV-1a 64-bit untuk hash 64 KB pertama berkas (cepat, cukup membedakan ROM). */
object Fnv64 {
    fun hash(bytes: ByteArray, len: Int = bytes.size): Long {
        var h = -3750763034362895579L   // 0xcbf29ce484222325
        for (i in 0 until len.coerceAtMost(bytes.size)) {
            h = h xor (bytes[i].toLong() and 0xFF)
            h *= 1099511628211L
        }
        return h
    }
    fun hex(h: Long): String = java.lang.Long.toHexString(h)
}

/**
 * P3 — mengenali rename/pindah berkas tanpa mengandalkan nama: varian yang HILANG dari scan dicocokkan dengan varian yang MUNCUL
 * lewat sidik jari. Cocok = ukuran sama dan (waktu ubah sama, atau hash 64 KB sama). Hanya kecocokan satu-lawan-satu yang dipakai;
 * bila ragu (lebih dari satu kandidat, atau berkas kembar) dilewati supaya data tidak pernah tertukar.
 */
object RenameMatcher {
    internal fun same(a: Fp, b: Fp): Boolean = a.size == b.size && (a.mtime == b.mtime || (a.head.isNotEmpty() && a.head == b.head))

    /** old id -> new id untuk varian yang dikenali sebagai berpindah/ganti nama. */
    fun match(old: List<VariantRef>, new: List<VariantRef>): Map<String, String> {
        val oldIds = old.map { it.id }.toSet()
        val newIds = new.map { it.id }.toSet()
        val missing = old.filter { it.id !in newIds && it.fp?.usable == true }
        val appeared = new.filter { it.id !in oldIds && it.fp?.usable == true }
        if (missing.isEmpty() || appeared.isEmpty()) return emptyMap()
        val candOfMissing = missing.associate { m -> m.id to appeared.filter { same(m.fp!!, it.fp!!) } }
        val candOfAppeared = appeared.associate { a -> a.id to missing.filter { same(it.fp!!, a.fp!!) } }
        val out = LinkedHashMap<String, String>()
        for (m in missing) {
            val c = candOfMissing.getValue(m.id)
            if (c.size == 1 && candOfAppeared.getValue(c[0].id).size == 1) out[m.id] = c[0].id
        }
        return out
    }
}

object RenamePlanner {
    /**
     * Rencana lengkap: pindah data varian, dan pindah data tingkat entri (tag, status, nama, platform, cover) bila entrinya ikut berganti
     * (judul berubah). Entri hanya dipindah bila entri lama sudah hilang total, entri baru memang baru, dan semua varian lama menuju
     * entri baru yang sama.
     */
    fun build(old: List<VariantRef>, new: List<VariantRef>): RenamePlan {
        val moves = RenameMatcher.match(old, new)
        if (moves.isEmpty()) return RenamePlan(emptyMap(), emptyMap())
        val oldEntryOf = old.associate { it.id to it.entry }
        val newEntryOf = new.associate { it.id to it.entry }
        val oldEntries = old.map { it.entry }.toSet()
        val newEntries = new.map { it.entry }.toSet()
        val targets = HashMap<String, MutableSet<String>>()
        for ((o, n) in moves) targets.getOrPut(oldEntryOf.getValue(o)) { HashSet() }.add(newEntryOf.getValue(n))
        val entryMoves = LinkedHashMap<String, String>()
        for ((oe, set) in targets) {
            val ne = set.singleOrNull() ?: continue
            if (oe != ne && oe !in newEntries && ne !in oldEntries) entryMoves[oe] = ne
        }
        return RenamePlan(moves, entryMoves)
    }
}
