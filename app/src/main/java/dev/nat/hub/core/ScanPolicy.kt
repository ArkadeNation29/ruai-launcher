package dev.nat.hub.core

/**
 * Kebijakan kapan memindai dan kapan mengecek ulang pelacak waktu. Kotlin murni.
 * Prinsip: pemindaian penyimpanan (J2ME + ROM) mahal dan perubahannya jarang, jadi tidak dilakukan
 * tiap hub dibuka; pelacak waktu murah dan harus cepat, jadi dijalankan segera dan dicek ulang singkat.
 */
object ScanPolicy {
    const val STORAGE_INTERVAL_MS = 30 * 60_000L
    const val RECHECK_WINDOW_MS = 10 * 60_000L

    /** Jeda cek ulang pelacak setelah hub dibuka (event UsageStats kadang terlambat beberapa detik). */
    val TRACKER_DELAYS_MS = longArrayOf(1_500L, 2_500L, 6_000L)

    /** Pindai penyimpanan bila belum pernah, sudah lewat interval, jam mundur, atau diminta manual. */
    fun shouldScanStorage(lastScanAt: Long?, now: Long, force: Boolean): Boolean =
        force || lastScanAt == null || now < lastScanAt || now - lastScanAt >= STORAGE_INTERVAL_MS

    /** Cek ulang pelacak hanya bila masih ada sesi terbuka, atau game baru diluncurkan lewat hub (< 10 menit lalu). */
    fun shouldRecheckTracker(openSessions: Int, lastLaunchAt: Long, now: Long): Boolean =
        openSessions > 0 || (lastLaunchAt > 0L && now - lastLaunchAt in 0..RECHECK_WINDOW_MS)
}
