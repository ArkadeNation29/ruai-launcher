package dev.nat.hub.core

/** Bentuk datar sebuah game/varian untuk berkas indeks (tanpa Android), supaya format simpan bisa dites di JVM. */
data class IndexVariant(
    val id: String, val label: String, val folder: String, val name: String,
    val size: Long = -1L, val mtime: Long = 0L, val head: String = "",   // P3: sidik jari berkas (-1 = bukan berkas)
)
data class IndexGame(
    val id: String, val title: String, val kind: String, val ref: String, val added: Long,
    val sourceName: String, val platform: String?, val variants: List<IndexVariant>,
)

/** Cap waktu ubah folder/berkas penting: path -> lastModified (DirCheck.MISSING = tidak ada saat disimpan). */
data class DirSnapshot(val stamps: Map<String, Long>)

/** [appStamp] = waktu pasang app saat indeks dibuat; berubah (instal baru) berarti aturan baca bisa berbeda, indeks dibuang. */
data class LibraryIndex(val appStamp: Long, val savedAt: Long, val games: List<IndexGame>, val dirs: DirSnapshot)

/** P2 — format simpan indeks perpustakaan: teks baris, field dipisah tab, karakter khusus di-escape. Rusak sedikit pun = null (dipindai ulang). */
object IndexCodec {
    private const val MAGIC = "GRIDX2"

    fun esc(s: String): String = buildString {
        for (c in s) when (c) {
            '\\' -> append("\\\\"); '\t' -> append("\\t"); '\n' -> append("\\n"); '\r' -> append("\\r")
            else -> append(c)
        }
    }

    fun unesc(s: String): String? {
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '\\') { out.append(c); i++; continue }
            if (i + 1 >= s.length) return null
            when (s[i + 1]) {
                '\\' -> out.append('\\'); 't' -> out.append('\t'); 'n' -> out.append('\n'); 'r' -> out.append('\r')
                else -> return null
            }
            i += 2
        }
        return out.toString()
    }

    fun encode(idx: LibraryIndex): String = buildString {
        append(MAGIC).append('\n')
        append("A\t").append(idx.appStamp).append('\t').append(idx.savedAt).append('\n')
        for ((p, s) in idx.dirs.stamps) append("D\t").append(esc(p)).append('\t').append(s).append('\n')
        for (g in idx.games) {
            append("G\t").append(esc(g.id)).append('\t').append(esc(g.title)).append('\t').append(esc(g.kind)).append('\t')
                .append(esc(g.ref)).append('\t').append(g.added).append('\t').append(esc(g.sourceName)).append('\t').append(esc(g.platform ?: "")).append('\n')
            for (v in g.variants) append("V\t").append(esc(v.id)).append('\t').append(esc(v.label)).append('\t').append(esc(v.folder)).append('\t').append(esc(v.name))
                .append('\t').append(v.size).append('\t').append(v.mtime).append('\t').append(esc(v.head)).append('\n')
        }
    }

    fun decode(text: String): LibraryIndex? {
        val lines = text.split('\n')
        if (lines.isEmpty() || lines[0] != MAGIC) return null
        var appStamp: Long? = null
        var savedAt = 0L
        val dirs = LinkedHashMap<String, Long>()
        val games = ArrayList<IndexGame>()
        var cur: IndexGame? = null
        var vars = ArrayList<IndexVariant>()
        fun flush() { cur?.let { games.add(it.copy(variants = vars.toList())) }; cur = null; vars = ArrayList() }
        for (line in lines.drop(1)) {
            if (line.isEmpty()) continue
            val f = line.split('\t')
            when (f[0]) {
                "A" -> { if (f.size != 3) return null; appStamp = f[1].toLongOrNull() ?: return null; savedAt = f[2].toLongOrNull() ?: return null }
                "D" -> { if (f.size != 3) return null; dirs[unesc(f[1]) ?: return null] = f[2].toLongOrNull() ?: return null }
                "G" -> {
                    if (f.size != 8) return null
                    flush()
                    val plat = unesc(f[7]) ?: return null
                    cur = IndexGame(
                        unesc(f[1]) ?: return null, unesc(f[2]) ?: return null, unesc(f[3]) ?: return null, unesc(f[4]) ?: return null,
                        f[5].toLongOrNull() ?: return null, unesc(f[6]) ?: return null, plat.ifEmpty { null }, emptyList(),
                    )
                }
                "V" -> {
                    if (f.size != 8 || cur == null) return null
                    vars.add(IndexVariant(
                        unesc(f[1]) ?: return null, unesc(f[2]) ?: return null, unesc(f[3]) ?: return null, unesc(f[4]) ?: return null,
                        f[5].toLongOrNull() ?: return null, f[6].toLongOrNull() ?: return null, unesc(f[7]) ?: return null,
                    ))
                }
                else -> return null
            }
        }
        flush()
        return LibraryIndex(appStamp ?: return null, savedAt, games, DirSnapshot(dirs))
    }
}

/** P2 — tingkat L0/L1: bandingkan cap waktu folder tersimpan dengan keadaan sekarang tanpa membuka isi folder. */
object DirCheck {
    const val MISSING = -1L

    /** Path yang cap waktunya berbeda dari yang tersimpan (termasuk yang hilang atau baru muncul). [stat] mengembalikan [MISSING] bila tidak ada. */
    fun changed(snap: DirSnapshot, stat: (String) -> Long): List<String> =
        snap.stamps.filter { (path, saved) -> stat(path) != saved }.keys.sorted()
}

enum class StorageAction { SKIP, FIRST_RUN, VERIFY, SCAN }

/** P2 — kapan memuat indeks, memeriksa, atau memindai penyimpanan (J2ME + ROM). Murni, dites. */
object StoragePlan {
    const val VERIFY_INTERVAL_MS = 30 * 60_000L

    /**
     * - tanpa izin: lewati. Manual ([force]): pindai penuh.
     * - belum ada indeks: pemakai baru ([firstTime]) TIDAK auto-detect (keadaan kosong + tombol Detect games);
     *   pemakai lama (sudah punya daftar dikenal) dipindai sekali untuk membuat indeks.
     * - ada indeks: periksa cap waktu folder saat cold start, ≥ 30 menit, atau jam mundur; selain itu lewati.
     */
    fun action(storageOk: Boolean, hasIndex: Boolean, firstTime: Boolean, lastCheckAt: Long?, now: Long, force: Boolean): StorageAction = when {
        !storageOk -> StorageAction.SKIP
        force -> StorageAction.SCAN
        !hasIndex -> if (firstTime) StorageAction.FIRST_RUN else StorageAction.SCAN
        lastCheckAt == null || now < lastCheckAt || now - lastCheckAt >= VERIFY_INTERVAL_MS -> StorageAction.VERIFY
        else -> StorageAction.SKIP
    }
}
