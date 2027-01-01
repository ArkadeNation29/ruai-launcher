package dev.nat.hub.core

/** Perubahan prefs yang dihitung murni: kunci yang dihapus dan kunci yang ditulis (nilai: Long, String, Boolean, atau Set<String>). */
data class PrefOps(val remove: Set<String>, val put: Map<String, Any>)

/** P3 — memindahkan data game yang berganti nama/lokasi dari id lama ke id baru. Murni (tanpa Android), dites. */
object RenameKeys {
    private val SETS = listOf("hidden", "pending", "extra", "known", "ge", "ig", "hd")
    private val ENTRY_COPY = listOf("ms:", "pf:", "ut:", "n:")                 // disalin ke entri baru bila belum ada
    private val ENTRY_DROP = listOf("ms:", "pf:", "ut:", "n:", "v:", "pal:", "ke:", "mc:", "mo:")

    /** Rantai a->b, b->c menjadi a->c, b->c (tujuan akhir); siklus dibuang. Dari pencocokan sungguhan rantai tak pernah terjadi, ini pengaman. */
    private fun resolve(moves: Map<String, String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for ((start, first) in moves) {
            var cur = first
            var steps = 0
            while (moves.containsKey(cur) && steps++ < 8) cur = moves.getValue(cur)
            if (cur != start && !moves.containsKey(cur)) out[start] = cur
        }
        return out
    }

    fun plan(all: Map<String, Any?>, rawVariantMoves: Map<String, String>, rawEntryMoves: Map<String, String>): PrefOps {
        val variantMoves = resolve(rawVariantMoves)
        val entryMoves = resolve(rawEntryMoves)
        val remove = LinkedHashSet<String>()
        val put = LinkedHashMap<String, Any>()
        fun cur(k: String): Any? = if (k in put) put[k] else if (k in remove) null else all[k]

        for ((old, new) in variantMoves) {
            if (old == new) continue
            // total, terakhir main, penanda hub: jumlahkan / ambil terbaru bila varian baru sudah punya data
            (all["t:$old"] as? Long)?.let { put["t:$new"] = ((cur("t:$new") as? Long) ?: 0L) + it; remove.add("t:$old") }
            for (p in listOf("l:", "hs:", "hub:")) (all["$p$old"] as? Long)?.let { put["$p$new"] = maxOf((cur("$p$new") as? Long) ?: 0L, it); remove.add("$p$old") }
            for ((k, v) in all) {
                if (!k.startsWith("d:") || v !is Long) continue
                val j = k.indexOf(':', 2)
                if (j <= 0 || k.substring(j + 1) != old) continue
                val nk = k.substring(0, j + 1) + new
                put[nk] = ((cur(nk) as? Long) ?: 0L) + v
                remove.add(k)
            }
        }
        for ((old, new) in entryMoves) {
            if (old == new) continue
            for (p in ENTRY_COPY) {
                val v = all["$p$old"] ?: continue
                if (cur("$p$new") == null) put["$p$new"] = v
            }
            (all["v:$old"] as? String)?.let { lastVariant -> if (cur("v:$new") == null) put["v:$new"] = variantMoves[lastVariant] ?: lastVariant }
            for (p in ENTRY_DROP) { if (all.containsKey("$p$old")) remove.add("$p$old") }
        }
        val idMap = variantMoves + entryMoves
        for (name in SETS) {
            @Suppress("UNCHECKED_CAST") val s = (all[name] as? Set<String>) ?: continue
            val moved = s.map { idMap[it] ?: it }.toSet()
            if (moved != s) put[name] = moved
        }
        for (k in remove) put.remove(k)
        return PrefOps(remove, put)
    }
}
