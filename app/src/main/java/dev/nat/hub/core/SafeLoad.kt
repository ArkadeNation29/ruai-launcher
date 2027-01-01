package dev.nat.hub.core

/** Pemuat aman (U4): sumber apa pun yang gagal atau mengembalikan null jatuh ke [orFallback]. Kotlin murni. */
object SafeLoad {
    /**
     * Jalankan [load]. Hasil null atau [Exception] -> [fallback], tidak pernah melempar.
     * [onError] untuk log; kalau ia sendiri melempar, diabaikan.
     */
    fun <T : Any> orFallback(fallback: T, onError: (Exception) -> Unit = {}, load: () -> T?): T =
        try {
            load() ?: fallback
        } catch (e: Exception) {
            runCatching { onError(e) }
            fallback
        }
}
