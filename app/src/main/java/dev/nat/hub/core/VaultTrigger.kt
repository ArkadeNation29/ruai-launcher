package dev.nat.hub.core

/** S4 — tombol gamepad yang boleh dipakai dalam kode trigger Brankas. Start dan Select dipakai sebagai kombinasi pembuka mode, bukan bagian kode. */
enum class PadKey { UP, DOWN, LEFT, RIGHT, A, B, X, Y, LB, RB }

/** Angka bawaan Brankas. Semuanya bisa diganti Nat di satu tempat ini. */
object VaultDefaults {
    val PAD_CODE: List<PadKey> = listOf(PadKey.UP, PadKey.X, PadKey.B)   // atas, kotak, bulat (kotak = X, bulat = B di Android)
    const val TAP_COUNT = 3
    const val TAP_GAP_MS = 600L           // jeda maksimum antar ketukan
    const val CHORD_WINDOW_MS = 300L      // Start dan Select harus ditekan hampir bersamaan
    const val PAD_KEY_GAP_MS = 3_000L     // jeda maksimum antar tombol saat mode dengar
    const val CODE_MIN = 3
    const val CODE_MAX = 8
    const val IDLE_MS = 5 * 60_000L       // Brankas terkunci setelah tanpa aktivitas selama ini
    const val BACKGROUND_GRACE_MS = 90_000L   // app ke latar lebih lama dari ini = terkunci
}

/** Trigger sentuh/mouse: [count] ketukan berurutan dengan jeda antar ketukan paling lama [gapMs]. */
class TapTrigger(private val count: Int = VaultDefaults.TAP_COUNT, private val gapMs: Long = VaultDefaults.TAP_GAP_MS) {
    private var n = 0
    private var last = 0L

    /** true tepat pada ketukan ke-[count]; hitungan lalu mulai dari nol lagi. */
    fun tap(nowMs: Long): Boolean {
        n = if (n > 0 && nowMs - last <= gapMs) n + 1 else 1
        last = nowMs
        if (n >= count) { n = 0; return true }
        return false
    }
}

/** Mendeteksi Start+Select ditekan bersamaan. Pemanggil mengabaikan event tahan-berulang (repeatCount > 0). */
class ChordDetector(private val windowMs: Long = VaultDefaults.CHORD_WINDOW_MS) {
    enum class Key { START, SELECT }

    private val downAt = longArrayOf(-1L, -1L)

    /** true saat kedua tombol sedang turun dan selisih tekan <= jendela; satu kali per kombinasi. */
    fun down(k: Key, nowMs: Long): Boolean {
        downAt[k.ordinal] = nowMs
        val other = downAt[1 - k.ordinal]
        if (other >= 0 && nowMs - other <= windowMs) {
            downAt[0] = -1L; downAt[1] = -1L
            return true
        }
        return false
    }

    fun up(k: Key) { downAt[k.ordinal] = -1L }
}

/**
 * Mode dengar setelah Start+Select: urutan tombol berikutnya dibandingkan dengan [code]. Selama [listening] pemanggil menelan semua tombol
 * (fungsi aslinya mati). Salah satu tombol salah = keluar mode (FAIL); jeda > [keyGapMs] = mode kedaluwarsa tanpa pesan.
 */
class PadListener(private val code: List<PadKey>, private val keyGapMs: Long = VaultDefaults.PAD_KEY_GAP_MS) {
    enum class Result { PROGRESS, MATCH, FAIL }

    var listening = false
        private set
    private var pos = 0
    private var lastAt = 0L

    fun begin(nowMs: Long) { listening = true; pos = 0; lastAt = nowMs }
    fun cancel() { listening = false; pos = 0 }

    /** Masih mode dengar? Sekaligus menutup mode yang sudah kedaluwarsa. */
    fun isActive(nowMs: Long): Boolean {
        if (listening && nowMs - lastAt > keyGapMs) cancel()
        return listening
    }

    /** null = tidak sedang mendengar (tombol diproses seperti biasa). */
    fun key(k: PadKey, nowMs: Long): Result? {
        if (code.isEmpty() || !isActive(nowMs)) return null
        lastAt = nowMs
        if (k != code[pos]) { cancel(); return Result.FAIL }
        pos++
        if (pos == code.size) { cancel(); return Result.MATCH }
        return Result.PROGRESS
    }
}

/** Aturan dan penyimpanan teks untuk kode urutan gamepad (bisa diganti Nat). */
object PadCode {
    fun isValid(code: List<PadKey>): Boolean = code.size in VaultDefaults.CODE_MIN..VaultDefaults.CODE_MAX

    fun encode(code: List<PadKey>): String = code.joinToString(",") { it.name }

    /** null bila kosong, ada tombol tak dikenal, atau panjang di luar batas. */
    fun decode(text: String?): List<PadKey>? {
        if (text.isNullOrBlank()) return null
        val keys = text.split(",").map { part -> PadKey.values().firstOrNull { it.name == part.trim() } ?: return null }
        return keys.takeIf { isValid(it) }
    }
}
