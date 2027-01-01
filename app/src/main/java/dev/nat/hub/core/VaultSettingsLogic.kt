package dev.nat.hub.core

/** S4c-3 — validasi pembuatan PIN: 4-6 angka dan kedua isian sama. */
object PinSetup {
    enum class Result { OK, BAD_FORMAT, MISMATCH }

    fun check(pin: String, confirm: String): Result = when {
        !PinLogic.isValidFormat(pin) -> Result.BAD_FORMAT
        pin != confirm -> Result.MISMATCH
        else -> Result.OK
    }
}

/** S4c-3 — penyusun kode urutan gamepad lewat tombol layar (tanpa gamepad fisik). Semua fungsi mengembalikan daftar baru. */
object PadCodeEdit {
    fun add(code: List<PadKey>, k: PadKey): List<PadKey> = if (code.size >= VaultDefaults.CODE_MAX) code else code + k
    fun undo(code: List<PadKey>): List<PadKey> = code.dropLast(1)
    fun clear(): List<PadKey> = emptyList()

    /** Tampilan ringkas untuk satu tombol: panah untuk D-pad, huruf untuk tombol lain; kotak = X dan bulat = B (nama PlayStation). */
    fun label(k: PadKey): String = when (k) {
        PadKey.UP -> "↑"
        PadKey.DOWN -> "↓"
        PadKey.LEFT -> "←"
        PadKey.RIGHT -> "→"
        PadKey.A -> "A ✕"
        PadKey.B -> "B ○"
        PadKey.X -> "X □"
        PadKey.Y -> "Y △"
        PadKey.LB -> "LB"
        PadKey.RB -> "RB"
    }

    /** Urutan dalam satu teks, mis. "↑ X □ B ○"; "—" bila kosong. */
    fun describe(code: List<PadKey>): String = if (code.isEmpty()) "—" else code.joinToString(" ") { label(it) }
}
