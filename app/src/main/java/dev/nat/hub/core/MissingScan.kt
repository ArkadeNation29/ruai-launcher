package dev.nat.hub.core

/** Judul + semua time id (varian) sebuah entri yang punya data tracking, disimpan supaya data bisa dibersihkan walau entri sudah lenyap. */
data class EntryMemo(val title: String, val timeIds: List<String>) {
    fun encode(): String = (listOf(title) + timeIds).joinToString(SEP.toString())

    companion object {
        private const val SEP = '\u001F'
        fun decode(s: String): EntryMemo? {
            val parts = s.split(SEP)
            if (parts.size < 2 || parts.drop(1).any { it.isEmpty() }) return null
            return EntryMemo(parts[0], parts.drop(1))
        }
    }
}

/** Serialisasi [MissingState] untuk prefs: "<hari-sehat-ms>|<cek-terakhir>|<0/1 diperingatkan>|<peringatan-terlihat>" (null = kosong). */
object MissingCodec {
    fun encode(s: MissingState): String =
        listOf(s.missingHealthyMs.toString(), s.lastCheckMs?.toString() ?: "", if (s.warned) "1" else "0", s.warningSeenAtMs?.toString() ?: "").joinToString("|")

    fun decode(raw: String): MissingState? {
        val p = raw.split("|")
        if (p.size != 4) return null
        val healthy = p[0].toLongOrNull() ?: return null
        if (healthy < 0) return null
        val last = if (p[1].isEmpty()) null else p[1].toLongOrNull() ?: return null
        val warned = when (p[2]) { "1" -> true; "0" -> false; else -> return null }
        val seen = if (p[3].isEmpty()) null else p[3].toLongOrNull() ?: return null
        return MissingState(healthy, last, warned, seen)
    }
}

/**
 * Tahap "sisa data": setelah data tracking game hilang dihapus, cover/tag/status manual/nama/platform dipertahankan
 * [OrphanLifecycle.PURGE_AFTER_MS] (sehat) kalau-kalau game dipasang ulang; lewat itu semuanya dibersihkan.
 */
data class OrphanState(val missingHealthyMs: Long = 0L, val lastCheckMs: Long? = null)

object OrphanCodec {
    fun encode(s: OrphanState): String = "${s.missingHealthyMs}|${s.lastCheckMs ?: ""}"

    fun decode(raw: String): OrphanState? {
        val p = raw.split("|")
        if (p.size != 2) return null
        val ms = p[0].toLongOrNull() ?: return null
        if (ms < 0) return null
        val last = if (p[1].isEmpty()) null else p[1].toLongOrNull() ?: return null
        return OrphanState(ms, last)
    }
}

data class OrphanOutcome(val state: OrphanState?, val purge: Boolean)

object OrphanLifecycle {
    /** Tenggat pembersihan sisa data: lebih pendek dari 14 hari peringatan game hilang. Ubah di sini bila perlu. */
    const val PURGE_AFTER_MS = 7L * 24 * 60 * 60 * 1000

    /** [state] null = tidak ada (tidak dipakai); hasil null berarti selesai (game kembali atau sudah dibersihkan). */
    fun onScan(state: OrphanState, nowMs: Long, healthy: Boolean, present: Boolean): OrphanOutcome {
        if (present) return OrphanOutcome(null, false)                      // dipasang ulang: sisa data berlaku lagi
        if (!healthy) return OrphanOutcome(state.copy(lastCheckMs = null), false)   // scan janggal: rantai diputus, tidak dihitung
        val delta = state.lastCheckMs?.let { (nowMs - it).coerceAtLeast(0L) } ?: 0L
        val total = state.missingHealthyMs + delta
        return if (total >= PURGE_AFTER_MS) OrphanOutcome(null, true) else OrphanOutcome(OrphanState(total, nowMs), false)
    }
}

/** Hasil satu putaran: id yang datanya dihapus, id yang sisa datanya dibersihkan. */
data class MissingRun(val deleted: Set<String>, val purged: Set<String>)

data class MissingScanResult(val states: Map<String, MissingState>, val warn: Set<String>, val delete: Set<String>, val suspect: Set<String> = emptySet())
data class OrphanScanResult(val states: Map<String, OrphanState>, val purge: Set<String>)

/** Nama cadangan bagi entri yang tidak punya catatan judul (mis. game tanpa data): bagian setelah jenis/sumber. */
object MissingNames {
    fun fallback(id: String): String = when {
        id.startsWith("app:") -> id.substring(4)
        id.startsWith("j2me:") -> id.substring(5)
        id.startsWith("emu:") -> {
            val j = id.indexOf(':', 4)
            if (j > 4) id.substring(j + 1) else id.substring(4)
        }
        else -> id
    }.ifEmpty { id }
}

/**
 * S3 — menjalankan [MissingLifecycle] untuk banyak entri sekaligus setelah satu scan.
 * Sumber (per jenis/platform) yang tidak sehat membuat entrinya tidak dihitung dan tidak dihapus sama sekali:
 * izin dicabut / penyimpanan tidak terpasang / folder kosong tidak boleh memicu penghapusan massal.
 * Pengaman tambahan: bila ≥ [MASS_MIN] entri satu sumber hilang sekaligus DAN setengah atau lebih dari entri sumber itu
 * (mis. SD card terpasang setengah-setengah), sumber itu dianggap tidak sehat pada scan ini.
 */
object MissingScan {
    const val MASS_MIN = 5

    /** "app:…" → "app", "j2me:…" → "j2me", "emu:<platform>:…" → "emu:<platform>"; lainnya null (diabaikan). */
    fun sourceOf(id: String): String? = when {
        id.startsWith("app:") -> "app"
        id.startsWith("j2me:") -> "j2me"
        id.startsWith("emu:") -> {
            val j = id.indexOf(':', 4)
            if (j > 4) id.substring(0, j) else null
        }
        else -> null
    }

    /** Sumber yang tampak "janggal" pada scan ini: banyak entri hilang sekaligus. */
    fun suspectSources(entryIds: Set<String>, presentIds: Set<String>): Set<String> {
        val bySource = entryIds.mapNotNull { id -> sourceOf(id)?.let { it to id } }.groupBy({ it.first }, { it.second })
        return bySource.filter { (_, ids) ->
            val missing = ids.count { it !in presentIds }
            missing >= MASS_MIN && missing * 2 >= ids.size
        }.keys
    }

    /**
     * [entryIds] = entri yang pernah terlihat, [presentIds] = entri pada scan ini (ada minimal satu varian),
     * [health] = kesehatan per sumber (kunci tak ada = tidak sehat). [states] hanya berisi yang bukan keadaan awal.
     */
    fun process(
        entryIds: Set<String>, presentIds: Set<String>, health: Map<String, Boolean>,
        states: Map<String, MissingState>, nowMs: Long,
    ): MissingScanResult {
        val suspect = suspectSources(entryIds, presentIds)
        val next = HashMap<String, MissingState>()
        val warn = HashSet<String>()
        val delete = HashSet<String>()
        for (id in entryIds) {
            val src = sourceOf(id) ?: continue
            val healthy = health[src] == true && src !in suspect
            val out = MissingLifecycle.onScan(states[id] ?: MissingState(), nowMs, healthy, id in presentIds)
            if (out.state != MissingState()) next[id] = out.state
            when (out.action) {
                MissingAction.SHOW_WARNING -> warn.add(id)
                MissingAction.DELETE_TRACKING -> delete.add(id)
                MissingAction.NONE -> {}
            }
        }
        return MissingScanResult(next, warn, delete, suspect)
    }

    /** Hitung mundur pembersihan sisa data entri yang datanya sudah dihapus. [suspect] dari [process] diperlakukan tidak sehat. */
    fun processOrphans(
        orphans: Map<String, OrphanState>, presentIds: Set<String>, health: Map<String, Boolean>,
        suspect: Set<String>, nowMs: Long,
    ): OrphanScanResult {
        val next = HashMap<String, OrphanState>()
        val purge = HashSet<String>()
        for ((id, st) in orphans) {
            val src = sourceOf(id)
            val healthy = src != null && health[src] == true && src !in suspect
            val out = OrphanLifecycle.onScan(st, nowMs, healthy, id in presentIds)
            out.state?.let { next[id] = it }
            if (out.purge) purge.add(id)
        }
        return OrphanScanResult(next, purge)
    }
}
