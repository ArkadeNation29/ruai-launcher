package dev.nat.hub.core

/** P3.2 — kandidat "nama baru" untuk game yang hilang. */
data class AskCandidate(val id: String, val entry: String, val title: String)

/** P3.2 — pertanyaan rename meragukan: data varian lama belum dipindah karena kandidatnya tidak satu-lawan-satu. */
data class RenameAsk(val oldId: String, val oldEntry: String, val title: String, val candidates: List<AskCandidate>)

object RenameAsks {
    /** Varian hilang yang punya kandidat tetapi tidak dipindah otomatis. [hasData] menyaring yang tidak ada datanya (tidak perlu ditanya). */
    fun find(old: List<VariantRef>, new: List<VariantRef>, titles: Map<String, String>, hasData: (String, String) -> Boolean): List<RenameAsk> {
        val auto = RenameMatcher.match(old, new)
        val oldIds = old.mapTo(HashSet()) { it.id }
        val newIds = new.mapTo(HashSet()) { it.id }
        val taken = auto.values.toHashSet()
        val appeared = new.filter { it.id !in oldIds && it.id !in taken && it.fp?.usable == true }
        return old.filter { it.id !in newIds && it.id !in auto && it.fp?.usable == true && hasData(it.id, it.entry) }.mapNotNull { m ->
            val c = appeared.filter { RenameMatcher.same(m.fp!!, it.fp!!) }.map { AskCandidate(it.id, it.entry, titles[it.entry] ?: it.entry) }
            if (c.isEmpty()) null else RenameAsk(m.id, m.entry, titles[m.entry] ?: m.entry, c)
        }
    }

    /** Buang pertanyaan yang sudah basi: berkas lama kembali, data lama sudah tidak ada, atau semua kandidat hilang. */
    fun prune(asks: List<RenameAsk>, present: Set<String>, hasData: (String, String) -> Boolean): List<RenameAsk> =
        asks.mapNotNull { a ->
            val c = a.candidates.filter { it.id in present }
            if (a.oldId in present || c.isEmpty() || !hasData(a.oldId, a.oldEntry)) null else a.copy(candidates = c)
        }

    fun merge(old: List<RenameAsk>, fresh: List<RenameAsk>): List<RenameAsk> =
        LinkedHashMap<String, RenameAsk>().apply { for (a in old + fresh) put(a.oldId, a) }.values.toList()

    /** Setelah dijawab (ya: [used] = kandidat terpilih; bukan: null) — pertanyaannya hilang, kandidat terpakai dibuang dari yang lain. */
    fun resolve(asks: List<RenameAsk>, oldId: String, used: String?): List<RenameAsk> =
        asks.mapNotNull { a ->
            if (a.oldId == oldId) return@mapNotNull null
            val c = a.candidates.filter { it.id != used }
            if (c.isEmpty()) null else a.copy(candidates = c)
        }

    /** Rencana pindah untuk jawaban "ya". Data tingkat entri hanya ikut bila entri lama sudah tidak ada di perpustakaan. */
    fun plan(ask: RenameAsk, chosen: AskCandidate, presentEntries: Set<String>): RenamePlan = RenamePlan(
        mapOf(ask.oldId to chosen.id),
        if (ask.oldEntry != chosen.entry && ask.oldEntry !in presentEntries) mapOf(ask.oldEntry to chosen.entry) else emptyMap(),
    )

    /** Ada yang layak dipindah: waktu, riwayat, status, platform, tag, nama kustom, atau status Diabaikan. */
    fun hasData(all: Map<String, Any?>, oldId: String, oldEntry: String): Boolean {
        if (listOf("t:$oldId", "l:$oldId", "hub:$oldId", "ms:$oldEntry", "pf:$oldEntry", "ut:$oldEntry", "n:$oldEntry").any { it in all }) return true
        if ((all["ig"] as? Set<*>)?.contains(oldEntry) == true) return true
        return all.keys.any { it.startsWith("d:") && it.indexOf(':', 2).let { j -> j > 0 && it.substring(j + 1) == oldId } }
    }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ')

    fun encode(asks: List<RenameAsk>): String = asks.joinToString("\n") { a ->
        (listOf(a.oldId, a.oldEntry, a.title) + a.candidates.flatMap { listOf(it.id, it.entry, it.title) }).joinToString("\t") { clean(it) }
    }

    fun decode(s: String): List<RenameAsk> = s.split('\n').mapNotNull { line ->
        val f = line.split('\t')
        if (f.size < 6 || f.size % 3 != 0) null
        else RenameAsk(f[0], f[1], f[2], f.drop(3).chunked(3).map { AskCandidate(it[0], it[1], it[2]) })
    }
}
