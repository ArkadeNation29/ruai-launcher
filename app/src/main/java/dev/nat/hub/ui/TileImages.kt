package dev.nat.hub.ui

import android.content.Context
import android.graphics.Bitmap.CompressFormat
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import dev.nat.hub.Covers
import dev.nat.hub.Game
import dev.nat.hub.Kind
import dev.nat.hub.core.DiskThumb
import dev.nat.hub.emuSource
import dev.nat.hub.loadIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/** Gambar satu tile. [ready] false = belum dimuat (tampilkan kotak kosong, bukan inisial). */
class TileArt(val ready: Boolean, val cover: Bitmap?, val logo: Bitmap?, val icon: Bitmap?) {
    companion object { val LOADING = TileArt(false, null, null, null) }
}

/**
 * Pemuatan gambar tile di luar thread utama + cache memori (LRU) + cache negatif ("memang tidak ada").
 * Cover/logo didecode diperkecil. Kunci memuat coverRev sehingga cover yang diganti otomatis dimuat ulang.
 * Ikon emulator dipakai bersama oleh semua game emulator itu.
 */
object TileImages {
    private val cache = object : LruCache<String, Bitmap>(32 * 1024) {   // ~32 MB
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val absent: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val ABSENT = Any()

    /** Maksimal 3 pemuatan gambar tile bersamaan, supaya decode tidak berebut CPU dengan UI saat pertama dibuka. */
    private val gate = Semaphore(3)

    /** Kunci bergaris: dua permintaan untuk kunci yang sama menunggu, lalu memakai hasil yang sama (tanpa decode ganda). */
    private val stripes = Array(16) { Any() }

    private fun coverKey(g: Game, rev: Int, big: Boolean) = "c:${g.id}:$rev:${if (big) "B" else "S"}"
    private fun logoKey(g: Game, rev: Int, big: Boolean) = "l:${g.id}:$rev:${if (big) "B" else "S"}"
    private fun iconKey(g: Game) = if (g.kind == Kind.EMU) "i:emu:${emuSource(g.ref).pkg}" else "i:${g.id}"

    private fun lookup(key: String): Any? = cache.get(key) ?: if (key in absent) ABSENT else null

    /** Hanya dari cache, tanpa IO. null = belum semuanya siap. */
    fun peek(g: Game, rev: Int, big: Boolean): TileArt? {
        val c = lookup(coverKey(g, rev, big)) ?: return null
        val l = lookup(logoKey(g, rev, big)) ?: return null
        val i = lookup(iconKey(g)) ?: return null
        return TileArt(true, c as? Bitmap, l as? Bitmap, i as? Bitmap)
    }

    suspend fun load(ctx: Context, g: Game, rev: Int, big: Boolean): TileArt = withContext(Dispatchers.IO) {
        gate.withPermit { TileArt(true, cover(ctx, g, rev, big), logo(ctx, g, rev, big), icon(ctx, g)) }
    }

    fun cover(ctx: Context, g: Game, rev: Int, big: Boolean): Bitmap? = fetch(coverKey(g, rev, big)) {
        val f = Covers.file(ctx, g.id)
        if (f.isFile) decodeSampled(f.path, if (big) 640 else 256) else null
    }

    fun logo(ctx: Context, g: Game, rev: Int, big: Boolean): Bitmap? = fetch(logoKey(g, rev, big)) {
        val f = Covers.logoFile(ctx, g.id)
        if (f.isFile) decodeSampled(f.path, if (big) 640 else 256) else null
    }

    /** Ikon app/emulator dirender dari APK (50-80 ms per ikon); hasilnya disimpan sebagai thumbnail kecil di cacheDir. */
    fun icon(ctx: Context, g: Game): Bitmap? = fetch(iconKey(g)) {
        when (g.kind) {
            Kind.J2ME -> loadIcon(ctx, g)
            Kind.APP -> diskIcon(ctx, g.ref) ?: loadIcon(ctx, g)
            Kind.EMU -> diskIcon(ctx, emuSource(g.ref).pkg) ?: loadIcon(ctx, g)
        }
    }

    private fun diskIcon(ctx: Context, pkg: String): Bitmap? = runCatching {
        val src = ctx.packageManager.getApplicationInfo(pkg, 0).sourceDir.orEmpty()
        if (src.isEmpty()) return@runCatching null
        val dir = File(ctx.cacheDir, "thumbs")
        val f = File(dir, DiskThumb.fileName(pkg, src))
        if (f.isFile) BitmapFactory.decodeFile(f.path)?.let { return@runCatching it }
        val bmp = ctx.packageManager.getApplicationIcon(pkg).toBitmap(128, 128)
        runCatching {
            dir.mkdirs()
            val prefix = DiskThumb.prefix(pkg)
            dir.listFiles { x -> x.name.startsWith(prefix) && x.name != f.name }?.forEach { it.delete() }
            FileOutputStream(f).use { bmp.compress(CompressFormat.WEBP_LOSSLESS, 100, it) }
        }
        bmp
    }.getOrNull()

    private inline fun fetch(key: String, make: () -> Bitmap?): Bitmap? {
        cache.get(key)?.let { return it }
        if (key in absent) return null
        synchronized(stripes[(key.hashCode() and 0x7fffffff) % stripes.size]) {
            cache.get(key)?.let { return it }
            if (key in absent) return null
            val b = Perf.time("decode $key", minMs = 8) { runCatching(make).getOrNull() }
            if (b != null) cache.put(key, b) else absent.add(key)
            return b
        }
    }

    private fun decodeSampled(path: String, maxPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val longSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (longSide <= 0) return null
        var sample = 1
        while (longSide / (sample * 2) >= maxPx) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

/** Gambar tile: nilai awal dari cache (tanpa kedip saat scroll), selebihnya dimuat async di IO. */
@Composable
fun rememberTileArt(g: Game, coverRev: Int, big: Boolean): TileArt {
    val ctx = LocalContext.current.applicationContext
    val art by produceState(TileImages.peek(g, coverRev, big) ?: TileArt.LOADING, g.id, coverRev, big) {
        value = TileImages.peek(g, coverRev, big) ?: TileImages.load(ctx, g, coverRev, big)
    }
    return art
}
