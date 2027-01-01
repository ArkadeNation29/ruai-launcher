package dev.nat.hub.core

/** Status siklus "game hilang" per entri (S3). Disimpan caller. */
data class MissingState(
    val missingHealthyMs: Long = 0L,
    val lastCheckMs: Long? = null,
    val warned: Boolean = false,
    val warningSeenAtMs: Long? = null,
)

enum class MissingAction { NONE, SHOW_WARNING, DELETE_TRACKING }
data class MissingOutcome(val state: MissingState, val action: MissingAction)

/**
 * S3 — game hilang. Dihitung hanya pada scan sehat. Setelah 14 hari sehat: peringatan.
 * Data tracking baru boleh dihapus >= 24 jam setelah peringatan TERLIHAT ([markWarningSeen]),
 * pada scan sehat dan game masih hilang. Game kembali = semua dibatalkan.
 * "Varian hilang bukan entri hilang": caller memanggil [onScan] per entri dengan present = ada minimal satu varian.
 */
object MissingLifecycle {
    const val WARN_AFTER_MS = 14L * 24 * 60 * 60 * 1000
    const val GRACE_MS = 24L * 60 * 60 * 1000

    /** Sehat = izin ada, folder terbaca, hasil tidak kosong. */
    fun isHealthy(permissionGranted: Boolean, folderReadable: Boolean, resultNonEmpty: Boolean): Boolean =
        permissionGranted && folderReadable && resultNonEmpty

    /**
     * Scan tidak sehat: tidak menghitung, tidak menghapus, dan memutus rantai waktu
     * (jeda tidak sehat tidak ikut terhitung). Jarak antar dua scan sehat yang sama-sama
     * kehilangan game dihitung penuh; jam mundur dihitung 0.
     */
    fun onScan(state: MissingState, nowMs: Long, healthy: Boolean, present: Boolean): MissingOutcome {
        if (!healthy) return MissingOutcome(state.copy(lastCheckMs = null), MissingAction.NONE)
        if (present) return MissingOutcome(MissingState(), MissingAction.NONE)
        val delta = state.lastCheckMs?.let { (nowMs - it).coerceAtLeast(0L) } ?: 0L
        val s = state.copy(missingHealthyMs = state.missingHealthyMs + delta, lastCheckMs = nowMs)
        if (s.missingHealthyMs < WARN_AFTER_MS) return MissingOutcome(s, MissingAction.NONE)
        if (!s.warned) return MissingOutcome(s.copy(warned = true), MissingAction.SHOW_WARNING)
        val seen = s.warningSeenAtMs
        if (seen != null && nowMs - seen >= GRACE_MS) return MissingOutcome(s, MissingAction.DELETE_TRACKING)
        return MissingOutcome(s, MissingAction.NONE)
    }

    /** Dipanggil UI saat banner/notifikasi benar-benar terlihat; hanya yang pertama dihitung. */
    fun markWarningSeen(state: MissingState, nowMs: Long): MissingState =
        if (state.warned && state.warningSeenAtMs == null) state.copy(warningSeenAtMs = nowMs) else state
}
