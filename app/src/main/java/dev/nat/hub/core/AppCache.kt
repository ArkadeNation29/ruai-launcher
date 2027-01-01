package dev.nat.hub.core

/** Hasil mahal per app (label dari resource APK, waktu pasang pertama) yang disimpan di disk. [fp] berubah bila app diperbarui. */
data class AppEntry(val pkg: String, val label: String, val added: Long, val fp: String)

/** Format simpan teks sederhana: baris header + satu baris per app, kolom dipisah tab, tab/baris-baru/backslash di-escape. Kotlin murni. */
object AppCacheCodec {
    private const val HEADER = "gamerack-appcache-v1"

    class Decoded(val locale: String, val entries: Map<String, AppEntry>)

    private fun esc(s: String): String = buildString {
        for (c in s) when (c) {
            '\\' -> append("\\\\"); '\t' -> append("\\t"); '\n' -> append("\\n"); '\r' -> append("\\r")
            else -> append(c)
        }
    }

    private fun unesc(s: String): String = buildString {
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (val n = s[i + 1]) { 't' -> append('\t'); 'n' -> append('\n'); 'r' -> append('\r'); else -> append(n) }
                i += 2
            } else { append(c); i++ }
        }
    }

    fun encode(locale: String, entries: Collection<AppEntry>): String = buildString {
        append(HEADER).append('\t').append(esc(locale)).append('\n')
        for (e in entries) {
            append(esc(e.pkg)).append('\t').append(esc(e.label)).append('\t').append(e.added).append('\t').append(esc(e.fp)).append('\n')
        }
    }

    /** Header salah/versi lain -> null. Baris rusak dilewati (tidak menggagalkan seluruh cache). */
    fun decode(text: String?): Decoded? {
        if (text.isNullOrEmpty()) return null
        val lines = text.split('\n')
        val head = lines.first().split('\t')
        if (head.size != 2 || head[0] != HEADER) return null
        val map = LinkedHashMap<String, AppEntry>()
        for (line in lines.drop(1)) {
            if (line.isEmpty()) continue
            val f = line.split('\t')
            if (f.size != 4) continue
            val added = f[2].toLongOrNull() ?: continue
            val e = AppEntry(unesc(f[0]), unesc(f[1]), added, unesc(f[3]))
            map[e.pkg] = e
        }
        return Decoded(unesc(head[1]), map)
    }
}

/** Memilah app yang cukup diambil dari cache dan yang harus dihitung ulang. */
object AppCachePlan {
    class Plan(val reuse: List<AppEntry>, val compute: List<String>)

    /** [current] = paket -> sidik jari saat ini. Cache dipakai hanya bila sidik jarinya sama persis. */
    fun split(current: Map<String, String>, cached: Map<String, AppEntry>): Plan {
        val reuse = ArrayList<AppEntry>()
        val compute = ArrayList<String>()
        for ((pkg, fp) in current) {
            val e = cached[pkg]
            if (e != null && e.fp == fp && fp.isNotEmpty()) reuse += e else compute += pkg
        }
        return Plan(reuse, compute)
    }

    /** Cache perlu ditulis ulang bila ada yang dihitung ulang atau ada app yang sudah dihapus. */
    fun isDirty(current: Map<String, String>, plan: Plan, cached: Map<String, AppEntry>): Boolean =
        plan.compute.isNotEmpty() || cached.keys.any { it !in current }
}

/** Nama berkas thumbnail ikon di disk: berubah bila lokasi APK berubah (tiap pembaruan app memberi lokasi baru). */
object DiskThumb {
    fun prefix(pkg: String): String = pkg.replace(Regex("[^A-Za-z0-9._-]"), "_") + "_"
    fun fileName(pkg: String, sourceDir: String): String = prefix(pkg) + "%08x".format(hash32(sourceDir)) + ".webp"

    /** FNV-1a 32-bit atas UTF-8 (mandiri, tidak bergantung berkas lain). */
    private fun hash32(s: String): Int {
        var h = 0x811C9DC5.toInt()
        for (b in s.toByteArray(Charsets.UTF_8)) h = (h xor (b.toInt() and 0xFF)) * 0x01000193
        return h xor (h ushr 15)
    }
}
