package dev.nat.hub.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import dev.nat.hub.Covers
import dev.nat.hub.Game
import dev.nat.hub.Jl
import dev.nat.hub.Kind
import dev.nat.hub.Store
import dev.nat.hub.core.CachedSeed
import dev.nat.hub.core.Fingerprint
import dev.nat.hub.core.PaletteRoles
import dev.nat.hub.core.SeedCache
import dev.nat.hub.core.SeedPicker
import dev.nat.hub.core.SeedRef
import dev.nat.hub.core.SeedSelect
import dev.nat.hub.core.SeedSource
import dev.nat.hub.core.Swatch
import dev.nat.hub.emuSource
import dev.nat.hub.loadIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * H6 — palet ikon (sisi Android, tipis). Logika ada di paket core (dites JVM).
 * Warna benih diekstrak SEKALI per sumber gambar, disimpan di prefs `pal:<id>`, dan dihitung ulang
 * hanya bila sumbernya berubah (kunci = sumber + mtime/ukuran berkas, atau waktu update paket).
 * Peran (container, onContainer, outline, aksen) diturunkan saat dipakai lewat [rememberGameRoles].
 */
object GamePalette {
    private val mem = ConcurrentHashMap<String, CachedSeed>()

    /** Ekstraksi dibatasi 2 sekaligus supaya ratusan tile tidak memicu lonjakan CPU/memori saat pertama dibuka. */
    private val gate = Semaphore(2)

    /**
     * Benih tersimpan (memori lalu prefs) TANPA cek kesegaran dan tanpa IO berat: dipakai sebagai nilai awal
     * supaya tile tidak berkedip netral setiap kali muncul di layar. Nilai basi diperbarui oleh [seed].
     */
    fun peek(store: Store, id: String): Int? =
        (mem[id] ?: SeedCache.decode(store.p.getString("pal:$id", null)))?.seed

    /** Warna benih game, atau null (tidak ada gambar / tidak ada warna berarti -> pakai netral Material You). Panggil dari coroutine. */
    suspend fun seed(ctx: Context, g: Game, store: Store, coverRev: Int = 0): Int? = withContext(Dispatchers.IO) {
        val ref = sourceOf(ctx, g)
        val stored = mem[g.id] ?: SeedCache.decode(store.p.getString("pal:${g.id}", null))
        if (stored != null && SeedCache.isFresh(stored, ref)) {
            mem[g.id] = stored
            return@withContext stored.seed
        }
        var seed: Int? = null
        if (ref != null) {
            val result = gate.withPermit {
                val bmp = loadBitmap(ctx, g, ref.source, coverRev) ?: return@withPermit null   // gagal muat: jangan simpan, coba lagi nanti
                Result.success(Perf.time("palette ${g.id}", minMs = 8) { runCatching { extractSeed(bmp) }.getOrNull() })
            } ?: return@withContext null
            seed = result.getOrNull()
        }
        val fresh = CachedSeed(SeedCache.keyOf(ref), seed)
        mem[g.id] = fresh
        store.p.edit().putString("pal:${g.id}", SeedCache.encode(fresh)).apply()
        seed
    }

    private fun fingerprint(f: File): Fingerprint? =
        f.takeIf { it.isFile }?.let { Fingerprint(it.lastModified(), it.length()) }

    private fun sourceOf(ctx: Context, g: Game): SeedRef? {
        val cover = fingerprint(Covers.file(ctx, g.id))
        val logo = fingerprint(Covers.logoFile(ctx, g.id))
        val icon = when (g.kind) {
            Kind.J2ME -> fingerprint(File("${Jl.ROOT}/${g.ref}/icon.png"))
            Kind.APP -> runCatching { Fingerprint(ctx.packageManager.getPackageInfo(g.ref, 0).lastUpdateTime, 0L) }.getOrNull()
            // belum ada cover/logo: pakai ikon emulator; begitu cover masuk, sumber otomatis berganti (kunci berubah)
            Kind.EMU -> runCatching { Fingerprint(ctx.packageManager.getPackageInfo(emuSource(g.ref).pkg, 0).lastUpdateTime, 0L) }.getOrNull()
        }
        return SeedSelect.choose(cover, logo, icon)
    }

    /** Bitmap kecil yang sama dengan yang dipakai tile (satu decode, satu cache). */
    private fun loadBitmap(ctx: Context, g: Game, source: SeedSource, coverRev: Int): Bitmap? = when (source) {
        SeedSource.COVER -> TileImages.cover(ctx, g, coverRev, false)
        SeedSource.LOGO -> TileImages.logo(ctx, g, coverRev, false)
        SeedSource.ICON -> TileImages.icon(ctx, g)
    }

    /** Piksel transparan dialasi putih supaya terbuang oleh filter bawaan Palette (putih diabaikan). */
    private fun extractSeed(bmp: Bitmap): Int? {
        val flat = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        Canvas(flat).apply {
            drawColor(AColor.WHITE)
            drawBitmap(bmp, 0f, 0f, null)
        }
        val palette = Palette.from(flat).maximumColorCount(16).generate()
        flat.recycle()
        return SeedPicker.pick(palette.swatches.map { Swatch(it.rgb and 0xFFFFFF, it.population) })
    }
}

/** Peran warna siap pakai untuk satu game. */
data class GameRoles(val container: Color, val onContainer: Color, val outline: Color, val accent: Color)

private fun argb(rgb: Int) = Color(0xFF000000.toInt() or (rgb and 0xFFFFFF))

/**
 * Peran warna game, atau null selama belum siap / tidak ada warna berarti (pemanggil memakai warna
 * netral dari MaterialTheme). [coverRev] naik saat cover diganti supaya sumber dicek ulang.
 */
@Composable
fun rememberGameRoles(g: Game, store: Store, coverRev: Int = 0): GameRoles? {
    val ctx = LocalContext.current
    val dark = isSystemInDarkTheme()
    val surface = MaterialTheme.colorScheme.surface.toArgb() and 0xFFFFFF
    val seed by produceState<Int?>(GamePalette.peek(store, g.id), g.id, coverRev) { value = GamePalette.seed(ctx, g, store, coverRev) }
    return remember(seed, dark, surface) {
        seed?.let { s ->
            val r = PaletteRoles.derive(s, dark, surface)
            GameRoles(argb(r.container), argb(r.onContainer), argb(r.outline), argb(r.accent))
        }
    }
}
