package dev.nat.hub

import android.content.Context
import dev.nat.hub.core.DirCheck
import dev.nat.hub.core.DirSnapshot
import dev.nat.hub.core.IndexCodec
import dev.nat.hub.core.IndexGame
import dev.nat.hub.core.IndexVariant
import dev.nat.hub.core.LibraryIndex
import java.io.File

/**
 * P2 — indeks perpustakaan penyimpanan (J2ME + ROM) di filesDir: daftar game + cap waktu folder. Cold start memuat indeks
 * (tanpa memindai) lalu memeriksa cap waktu; pemindaian penuh hanya bila ada folder yang berubah atau diminta manual.
 */
object IndexStore {
    private const val FILE = "library-index.txt"

    /** Waktu pasang app: berubah tiap instal baru, jadi indeks buatan aturan baca lama tidak dipakai. */
    fun appStamp(ctx: Context): Long = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime }.getOrDefault(0L)

    fun load(ctx: Context): LibraryIndex? {
        val f = File(ctx.filesDir, FILE)
        if (!f.isFile) return null
        val idx = runCatching { IndexCodec.decode(f.readText()) }.getOrNull() ?: return null
        return if (idx.appStamp == appStamp(ctx)) idx else null
    }

    fun save(ctx: Context, idx: LibraryIndex) {
        val f = File(ctx.filesDir, FILE)
        val tmp = File(ctx.filesDir, "$FILE.tmp")
        runCatching {
            tmp.writeText(IndexCodec.encode(idx))
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    fun stat(path: String): Long = File(path).let { if (it.exists()) it.lastModified() else DirCheck.MISSING }

    /** Cap waktu yang cukup untuk mendeteksi perubahan tanpa membuka isi folder: root + subfolder langsung (+ berkas id emulator). */
    fun snapshotDirs(): DirSnapshot {
        val out = LinkedHashMap<String, Long>()
        fun stamp(f: File) { out[f.path] = stat(f.path) }
        val jl = File(Jl.ROOT)
        stamp(jl)
        jl.listFiles { f -> f.isDirectory }?.forEach { stamp(it) }
        val rom = File(Emu.ROM_ROOT)
        stamp(rom)
        rom.listFiles { f -> f.isDirectory && f.name.lowercase() !in Emu.SKIP }?.forEach { stamp(it) }
        for (s in EMU_SOURCES) s.idFile?.let { stamp(File(rom, it)) }
        return DirSnapshot(out)
    }

    fun fromGames(games: List<Game>, savedAt: Long, dirs: DirSnapshot, ctx: Context): LibraryIndex = LibraryIndex(
        appStamp(ctx), savedAt,
        games.map { g ->
            IndexGame(
                g.id, g.title, g.kind.name, g.ref, g.added, g.sourceName, g.platform,
                g.variants.map { IndexVariant(it.id, it.label, it.folder, it.name, it.size, it.mtime, it.head) },
            )
        },
        dirs,
    )

    fun toGames(idx: LibraryIndex): List<Game> = idx.games.mapNotNull { g ->
        val kind = runCatching { Kind.valueOf(g.kind) }.getOrNull() ?: return@mapNotNull null
        Game(
            id = g.id, title = g.title, kind = kind, ref = g.ref, added = g.added,
            variants = g.variants.map { Variant(it.id, it.label, it.folder, it.name, it.size, it.mtime, it.head) },
            sourceName = g.sourceName, platform = g.platform,
        )
    }
}
