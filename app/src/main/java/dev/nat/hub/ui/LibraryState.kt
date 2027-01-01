package dev.nat.hub.ui

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import dev.nat.hub.EMU_SOURCES
import dev.nat.hub.Game
import dev.nat.hub.Jl
import dev.nat.hub.Kind
import dev.nat.hub.Store

/**
 * Hasil pemindaian terakhir, disimpan di level proses (selamat dari rotasi/rekreasi Activity).
 * Penyimpanan (J2ME + ROM) dipindai jarang; app dipindai ulang hanya bila himpunan paket launcher berubah.
 */
object LibraryState {
    @Volatile var storage: List<Game>? = null
    @Volatile var storageAt: Long? = null
    @Volatile var apps: List<Game>? = null
    @Volatile var appNames: Set<String>? = null
    /** P2: cap waktu folder dari indeks/pemindaian terakhir, dan apakah indeks sudah ada. */
    @Volatile var dirs: dev.nat.hub.core.DirSnapshot = dev.nat.hub.core.DirSnapshot(emptyMap())
    @Volatile var hasIndex: Boolean = false
    /** Info untuk dialog Kelola: 0 = belum ada, 1 = dimuat dari indeks, 2 = pindai penuh; waktu dalam ms. */
    @Volatile var infoKind: Int = 0
    @Volatile var infoLoadMs: Long = 0L
    @Volatile var infoVerifyMs: Long = 0L
    @Volatile var infoScanMs: Long = 0L

    fun combined(): List<Game> = (storage ?: emptyList()) + (apps ?: emptyList())
}

@Volatile private var lastNames: Set<String>? = null
@Volatile private var lastNamesAt = 0L
private const val NAMES_MAX_AGE_MS = 10_000L

/**
 * Himpunan nama paket yang punya ikon launcher: satu panggilan binder, tanpa memuat label/ikon.
 * Hasilnya dipakai ulang maksimal 10 detik (resume beruntun tidak perlu bertanya lagi) kecuali [force].
 */
fun launcherPackages(ctx: Context, force: Boolean = false): Set<String> {
    val now = SystemClock.elapsedRealtime()
    val cached = lastNames
    if (!force && cached != null && now - lastNamesAt < NAMES_MAX_AGE_MS) return cached
    val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val r = ctx.packageManager.queryIntentActivities(q, 0).map { it.activityInfo.packageName }.toSet()
    lastNames = r
    lastNamesAt = now
    return r
}

/** Paket yang dipantau pelacak waktu. Sebelum pemindaian pertama selesai dipakai daftar tersimpan dari sesi lalu. */
fun watchedPackages(store: Store, apps: List<Game>?): Set<String> {
    val appPkgs: Set<String> = apps?.filter { it.kind == Kind.APP && store.isTracked(it) }?.map { it.ref }?.toSet()
        ?: (store.p.getStringSet("watchedPk", emptySet()) ?: emptySet())
    return appPkgs + Jl.PKG + EMU_SOURCES.map { it.pkg }
}
