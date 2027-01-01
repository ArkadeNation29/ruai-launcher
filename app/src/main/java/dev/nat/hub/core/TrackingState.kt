package dev.nat.hub.core

/** Tiga status pelacakan sebuah game: dilacak, diabaikan (tampil tetapi tidak dilacak), atau dikeluarkan dari app. */
enum class Tracking { TRACKED, IGNORED, REMOVED }

/**
 * S5 — aturan status pelacakan. "Disembunyikan" (concealed) adalah game rahasia, atribut terpisah di atas status ini: tampil hanya di Brankas,
 * waktunya tetap dicatat bila dilacak, tetapi tidak dihitung di Dashboard (S4).
 */
object TrackingState {
    fun of(removed: Boolean, ignored: Boolean): Tracking = when {
        removed -> Tracking.REMOVED
        ignored -> Tracking.IGNORED
        else -> Tracking.TRACKED
    }

    /** Waktu main direkam. */
    fun records(t: Tracking): Boolean = t == Tracking.TRACKED

    /** Masuk statistik Dashboard (podium, total, mingguan, hari ini, riwayat). */
    fun inStats(t: Tracking): Boolean = t == Tracking.TRACKED

    /** Terdaftar di app (koleksi, Kelola game); yang dikeluarkan tidak terdaftar. */
    fun listed(t: Tracking): Boolean = t != Tracking.REMOVED

    /** Tampil di Home: terdaftar dan tidak disembunyikan. */
    fun onHome(t: Tracking, concealed: Boolean): Boolean = listed(t) && !concealed

    /** Masuk total/podium/mingguan Dashboard: dilacak dan bukan game rahasia (waktu game rahasia tetap dicatat, tetapi tidak dihitung). */
    fun inDashboard(t: Tracking, concealed: Boolean): Boolean = inStats(t) && !concealed

    /** Tampil di layar Brankas: terdaftar dan disembunyikan. Brankas yang terbuka tidak mencampur game rahasia ke Home. */
    fun inVault(t: Tracking, concealed: Boolean): Boolean = listed(t) && concealed
}
