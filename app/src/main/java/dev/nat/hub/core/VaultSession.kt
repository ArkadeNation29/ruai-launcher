package dev.nat.hub.core

/**
 * Status buka Brankas, hanya di memori (proses mati = terkunci). Terkunci bila: layar mati; app di latar lebih lama dari [graceMs];
 * atau tanpa aktivitas selama [idleMs]. Aktivitas (sentuh, gulir, sorot digerakkan, tombol) memanggil [touch] dan mengulang hitungan.
 */
class VaultSession(private val idleMs: Long = VaultDefaults.IDLE_MS, private val graceMs: Long = VaultDefaults.BACKGROUND_GRACE_MS) {
    private var open = false
    private var lastActive = 0L
    private var leftAt = -1L

    /** Menilai kedaluwarsa idle lebih dulu; selama app di latar, idle tidak dihitung (masa tenggang yang berlaku). */
    fun isOpen(nowMs: Long): Boolean {
        if (open && leftAt < 0 && nowMs - lastActive > idleMs) lock()
        return open
    }

    fun unlock(nowMs: Long) { open = true; lastActive = nowMs; leftAt = -1L }
    fun lock() { open = false; leftAt = -1L }
    fun screenOff() = lock()

    fun touch(nowMs: Long) { if (isOpen(nowMs)) lastActive = nowMs }

    fun toBackground(nowMs: Long) { if (open && leftAt < 0) leftAt = nowMs }

    fun toForeground(nowMs: Long) {
        if (open && leftAt >= 0) {
            if (nowMs - leftAt > graceMs) lock() else lastActive = nowMs
        }
        leftAt = -1L
    }
}
