package dev.nat.hub

import android.content.Context
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Platform = tag utama untuk pengelompokan. sys = nama sistem di libretro (untuk indeks dan repo gambar);
 * null = tidak ada di libretro (J2ME, Android).
 */
data class Platform(val id: String, val name: String, val sys: String? = null)

val PLATFORMS = listOf(
    Platform("nes", "NES", "Nintendo - Nintendo Entertainment System"),
    Platform("snes", "SNES", "Nintendo - Super Nintendo Entertainment System"),
    Platform("gb", "Game Boy", "Nintendo - Game Boy"),
    Platform("gbc", "Game Boy Color", "Nintendo - Game Boy Color"),
    Platform("gba", "Game Boy Advance", "Nintendo - Game Boy Advance"),
    Platform("sms", "Master System", "Sega - Master System - Mark III"),
    Platform("md", "Mega Drive / Genesis", "Sega - Mega Drive - Genesis"),
    Platform("gg", "Game Gear", "Sega - Game Gear"),
    Platform("pce", "PC Engine", "NEC - PC Engine - TurboGrafx 16"),
    Platform("pcecd", "PC Engine CD", "NEC - PC Engine CD - TurboGrafx-CD"),
    Platform("psp", "PSP", "Sony - PlayStation Portable"),
    Platform("gc", "GameCube", "Nintendo - GameCube"),
    Platform("wii", "Wii", "Nintendo - Wii"),
    Platform("psx", "PlayStation", "Sony - PlayStation"),
    Platform("j2me", "J2ME"),
    Platform("android", "Android"),
)

fun platformById(id: String?): Platform? = PLATFORMS.firstOrNull { it.id == id }
fun platformName(id: String): String = platformById(id)?.name ?: id

/** Satu kandidat: nama game di libretro pada satu platform, dan gambar apa saja yang tersedia. */
data class Cand(val platform: Platform, val name: String, val score: Int, val hasCover: Boolean, val hasLogo: Boolean)

/** Kandidat beserta gambar pratinjaunya (boxart kalau ada, kalau tidak logo). */
data class Hit(val cand: Cand, val preview: ByteArray)

private val bracket = Regex("""\s*[(\[][^)\]]*[)\]]""")
private val nonAlnum = Regex("[^a-z0-9]+")
private val special = Regex("[&*/:`<>?\\\\|]")

private fun norm(s: String): String = s.lowercase().replace(bracket, " ").replace(nonAlnum, " ").trim()

private class Entry(val name: String, val hasCover: Boolean, val hasLogo: Boolean) {
    val norm: String = norm(name)
}

private class Index(val entries: List<Entry>, val byName: Map<String, Entry>)

/**
 * Cover dan logo dari libretro-thumbnails. DAFTAR nama gambar per sistem sudah dibundel di dalam app
 * (assets/thumbs, dibuat dengan tools/make_thumb_index.sh), jadi pencarian offline dan cepat. Hanya gambarnya
 * yang diunduh (lewat raw.githubusercontent.com), saat lo memilih atau menampilkan kandidat.
 */
object Thumbs {
    private const val TH = "https://raw.githubusercontent.com/libretro-thumbnails"

    private val indexes = HashMap<String, Index>()
    private val empty = Index(emptyList(), emptyMap())
    private var cleaned = false

    private fun enc(s: String) = Uri.encode(s).replace("(", "%28").replace(")", "%29").replace("'", "%27")

    /** libretro mengganti karakter & * / : ` < > ? \ | pada nama file dengan _ */
    fun sanitize(n: String) = n.replace(special, "_")

    private fun url(p: Platform, folder: String, name: String): String =
        "$TH/${p.sys!!.replace(' ', '_')}/master/$folder/${enc(sanitize(name))}.png"

    fun boxUrl(p: Platform, name: String) = url(p, "Named_Boxarts", name)
    fun logoUrl(p: Platform, name: String) = url(p, "Named_Logos", name)

    // ---------- jaringan (hanya untuk gambar) ----------

    private fun bytes(url: String): ByteArray? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 40_000
        c.setRequestProperty("User-Agent", "Hub-Android")
        try { if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null } finally { c.disconnect() }
    }.getOrNull()

    // ---------- indeks bawaan ----------

    @Synchronized
    private fun index(ctx: Context, p: Platform): Index {
        val sys = p.sys ?: return empty
        if (!cleaned) {   // sisa unduhan daftar nama dari versi sebelumnya tidak dipakai lagi
            cleaned = true
            File(ctx.filesDir, "thumbs").deleteRecursively()
        }
        return indexes.getOrPut(sys) {
            val list = ArrayList<Entry>()
            runCatching {
                ctx.assets.open("thumbs/" + sys.replace(' ', '_') + ".txt").bufferedReader(Charsets.UTF_8).useLines { lines ->
                    for (line in lines) {
                        val i = line.lastIndexOf('\t')
                        if (i <= 0) continue
                        val flags = line.substring(i + 1)
                        list.add(Entry(line.substring(0, i), 'B' in flags, 'L' in flags))
                    }
                }
            }
            Index(list, list.associateBy { it.name })
        }
    }

    // ---------- pencarian (offline) ----------

    private fun score(nq: String, tokens: List<String>, nc: String): Int = when {
        nc == nq -> 80
        nc.startsWith("$nq ") -> 60
        tokens.size >= 2 && nc.split(' ').toSet().containsAll(tokens) -> 40
        else -> 0
    }

    /** Platform yang dicari untuk satu game: platform-nya kalau sudah diketahui, kalau tidak daftar dari emulatornya. */
    fun searchPlatforms(g: Game, all: Boolean = false): List<Platform> {
        if (all) return PLATFORMS.filter { it.sys != null }
        platformById(g.platform)?.takeIf { it.sys != null }?.let { return listOf(it) }
        if (g.kind == Kind.EMU) return emuSource(g.ref).platforms.mapNotNull { platformById(it) }
        return emptyList()
    }

    /** Nama file ROM / label persis sama dengan nama di libretro. */
    fun exactCandidates(ctx: Context, g: Game, platforms: List<Platform>): List<Cand> {
        val names = g.variants.map { it.name }.filter { it.isNotBlank() }.distinct()
        val out = ArrayList<Cand>()
        for (p in platforms) {
            val idx = index(ctx, p)
            for (n in names) idx.byName[sanitize(n)]?.let { out.add(Cand(p, it.name, 100, it.hasCover, it.hasLogo)) }
        }
        return out
    }

    /** Pencarian judul (tanpa tanda kurung) di nama-nama tiap platform. */
    fun fuzzy(ctx: Context, query: String, platforms: List<Platform>): List<Cand> {
        val nq = norm(query)
        if (nq.isEmpty()) return emptyList()
        val tokens = nq.split(' ')
        val out = ArrayList<Cand>()
        for (p in platforms) {
            val found = ArrayList<Cand>()
            for (e in index(ctx, p).entries) {
                val s = score(nq, tokens, e.norm)
                if (s > 0) found.add(Cand(p, e.name, s, e.hasCover, e.hasLogo))
            }
            out.addAll(found.sortedWith(compareByDescending<Cand> { it.score }.thenBy { it.name.length }).take(6))
        }
        return out
    }

    fun search(ctx: Context, g: Game, query: String, platforms: List<Platform>): List<Cand> {
        val res = LinkedHashMap<String, Cand>()
        for (c in exactCandidates(ctx, g, platforms)) res["${c.platform.id}|${c.name}"] = c
        for (c in fuzzy(ctx, query, platforms)) res.putIfAbsent("${c.platform.id}|${c.name}", c)
        return res.values.sortedWith(compareByDescending<Cand> { it.score }.thenBy { it.name.length }).take(20)
    }

    // ---------- gambar ----------

    /** Unduh gambar pratinjau semua kandidat (4 sekaligus); yang gagal diunduh dibuang. */
    fun loadPreviews(cands: List<Cand>): List<Hit> {
        val pool = Executors.newFixedThreadPool(4)
        try {
            val futures = cands.map { c ->
                pool.submit(Callable {
                    bytes(if (c.hasCover) boxUrl(c.platform, c.name) else logoUrl(c.platform, c.name))
                })
            }
            return cands.zip(futures).mapNotNull { (c, f) -> f.get()?.let { Hit(c, it) } }
        } finally {
            pool.shutdown()
        }
    }

    /** Boxart dan logo asli satu kandidat (null kalau tidak ada atau gagal diunduh). */
    fun fetchAssets(c: Cand): Pair<ByteArray?, ByteArray?> {
        val box = if (c.hasCover) bytes(boxUrl(c.platform, c.name)) else null
        val logo = if (c.hasLogo) bytes(logoUrl(c.platform, c.name)) else null
        return box to logo
    }

    /** Pencocokan massal: hanya kalau tepat satu platform punya nama yang persis sama. */
    fun autoPick(ctx: Context, g: Game): Pair<Cand, Pair<ByteArray?, ByteArray?>>? = runCatching {
        val ex = exactCandidates(ctx, g, searchPlatforms(g))
        if (ex.size != 1) return@runCatching null
        val assets = fetchAssets(ex[0])
        if (assets.first == null && assets.second == null) null else ex[0] to assets
    }.getOrNull()
}
