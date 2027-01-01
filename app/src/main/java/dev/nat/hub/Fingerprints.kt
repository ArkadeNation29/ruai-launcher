package dev.nat.hub

import dev.nat.hub.core.Fnv64
import java.io.File

/**
 * P3 — mengisi sidik jari tiap varian berbasis berkas: ROM (berkasnya) dan J2ME (converted.dex.conf).
 * Ukuran + waktu ubah murah; hash 64 KB pertama hanya dihitung bila berkas baru atau berubah (selain itu dipakai ulang dari pindai sebelumnya).
 * Varian tanpa berkas (daftar ID Lemuroid) dilewati.
 */
object Fingerprints {
    private const val HEAD_BYTES = 64 * 1024

    fun fill(games: List<Game>, before: List<Game>): List<Game> {
        val prev = HashMap<String, Variant>()
        for (g in before) for (v in g.variants) prev[v.id] = v
        return games.map { g ->
            if (g.kind != Kind.J2ME && g.kind != Kind.EMU) g
            else g.copy(variants = g.variants.map { v -> fillOne(g, v, prev[v.id]) })
        }
    }

    private fun fileOf(g: Game, v: Variant): File? = when (g.kind) {
        Kind.J2ME -> File(File(Jl.ROOT, v.folder), "converted.dex.conf")
        Kind.EMU -> if (emuSource(g.ref).idFile != null) null else File(Emu.ROM_ROOT, v.folder)
        else -> null
    }

    private fun fillOne(g: Game, v: Variant, old: Variant?): Variant {
        val f = fileOf(g, v) ?: return v
        if (!f.isFile) return v
        val size = f.length()
        val mtime = f.lastModified()
        val head = if (old != null && old.size == size && old.mtime == mtime && old.head.isNotEmpty()) old.head else headHash(f)
        return v.copy(size = size, mtime = mtime, head = head)
    }

    private fun headHash(f: File): String = runCatching {
        val buf = ByteArray(HEAD_BYTES)
        var n = 0
        f.inputStream().use { s ->
            while (n < buf.size) {
                val r = s.read(buf, n, buf.size - n)
                if (r <= 0) break
                n += r
            }
        }
        if (n <= 0) "" else Fnv64.hex(Fnv64.hash(buf, n))
    }.getOrDefault("")
}
