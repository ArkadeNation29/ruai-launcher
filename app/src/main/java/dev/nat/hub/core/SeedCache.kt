package dev.nat.hub.core

/** Sidik jari sumber gambar: (mtime, ukuran) untuk berkas, (lastUpdateTime, 0) untuk paket. */
data class Fingerprint(val a: Long, val b: Long)

/** Urutan sumber mengikuti H4: cover, logo, ikon. */
enum class SeedSource { COVER, LOGO, ICON }

data class SeedRef(val source: SeedSource, val fp: Fingerprint) {
    val key: String get() = "${source.name.lowercase()}:${fp.a}:${fp.b}"
}

/** Hasil tersimpan di prefs (`pal:<id>`). [seed] null = sudah diperiksa dan memang tidak ada warna berarti. */
data class CachedSeed(val key: String, val seed: Int?)

object SeedSelect {
    /** Sumber pertama yang ada: cover > logo > ikon. Tidak ada satu pun -> null. */
    fun choose(cover: Fingerprint?, logo: Fingerprint?, icon: Fingerprint?): SeedRef? = when {
        cover != null -> SeedRef(SeedSource.COVER, cover)
        logo != null -> SeedRef(SeedSource.LOGO, logo)
        icon != null -> SeedRef(SeedSource.ICON, icon)
        else -> null
    }
}

/** Format simpan: "<kunci>|<RRGGBB atau ->". Kunci berubah bila sumber atau sidik jarinya berubah. */
object SeedCache {
    const val NONE_KEY = "none"
    private val HEX = Regex("[0-9a-fA-F]{6}")

    fun keyOf(ref: SeedRef?): String = ref?.key ?: NONE_KEY

    fun encode(c: CachedSeed): String =
        c.key + "|" + (c.seed?.let { "%06X".format(it and 0xFFFFFF) } ?: "-")

    /** Teks rusak/kosong -> null (memicu ekstraksi ulang). */
    fun decode(s: String?): CachedSeed? {
        if (s.isNullOrEmpty()) return null
        val i = s.lastIndexOf('|')
        if (i <= 0) return null
        val key = s.substring(0, i)
        val v = s.substring(i + 1)
        return when {
            v == "-" -> CachedSeed(key, null)
            HEX.matches(v) -> CachedSeed(key, v.toInt(16))
            else -> null
        }
    }

    /** Segar bila kunci tersimpan sama dengan kunci sumber sekarang. */
    fun isFresh(stored: CachedSeed, ref: SeedRef?): Boolean = stored.key == keyOf(ref)
}
