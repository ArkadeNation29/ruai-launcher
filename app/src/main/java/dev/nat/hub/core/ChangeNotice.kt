package dev.nat.hub.core

/** P2.2 — kartu perubahan: aturan kapan tampil dan bagaimana daftar folder yang berubah ditampilkan. */
object ChangeNotice {
    private val PREFIXES = listOf("/storage/emulated/0/", "/sdcard/", "/storage/")

    /** Kunci unik daftar folder berubah (tidak bergantung urutan): kartu yang sudah ditutup muncul lagi bila daftarnya berbeda. */
    fun key(dirs: List<String>): String = dirs.sorted().joinToString("|")

    /** Tampil bila ada folder berubah, tidak sedang memindai, dan daftarnya belum ditutup pemakai. */
    fun visible(dirs: List<String>, dismissedKey: String?, scanning: Boolean): Boolean =
        dirs.isNotEmpty() && !scanning && key(dirs) != dismissedKey

    /** Nama pendek untuk ditampilkan: buang awalan penyimpanan internal, mis. /storage/emulated/0/Games/PSP -> Games/PSP. */
    fun shortName(path: String): String {
        var p = path.trimEnd('/')
        for (prefix in PREFIXES) if (p.startsWith(prefix)) { p = p.removePrefix(prefix); break }
        return p.ifEmpty { "/" }
    }

    data class Summary(val names: List<String>, val more: Int)

    /** Maksimal [max] nama terurut abjad; sisanya dihitung di [Summary.more]. */
    fun summary(dirs: List<String>, max: Int = 8): Summary {
        val n = dirs.map(::shortName).sorted()
        return Summary(n.take(max), (n.size - max).coerceAtLeast(0))
    }
}
