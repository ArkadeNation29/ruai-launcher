package dev.nat.hub.core

/** Kode tombol Android (nilai android.view.KeyEvent.KEYCODE_*), ditulis sebagai angka supaya logika ini murni dan bisa dites tanpa Android. */
object PadKeyCodes {
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22
    const val BUTTON_A = 96
    const val BUTTON_B = 97
    const val BUTTON_X = 99
    const val BUTTON_Y = 100
    const val BUTTON_L1 = 102
    const val BUTTON_R1 = 103
    const val BUTTON_START = 108
    const val BUTTON_SELECT = 109

    /** Tombol yang boleh menjadi bagian kode urutan Brankas; null untuk tombol lain. Kotak = X dan bulat = B di Android. */
    fun toPadKey(code: Int): PadKey? = when (code) {
        DPAD_UP -> PadKey.UP
        DPAD_DOWN -> PadKey.DOWN
        DPAD_LEFT -> PadKey.LEFT
        DPAD_RIGHT -> PadKey.RIGHT
        BUTTON_A -> PadKey.A
        BUTTON_B -> PadKey.B
        BUTTON_X -> PadKey.X
        BUTTON_Y -> PadKey.Y
        BUTTON_L1 -> PadKey.LB
        BUTTON_R1 -> PadKey.RB
        else -> null
    }
}

/**
 * S4c-2 — penghubung tombol gamepad ke [VaultController]: Start+Select bersamaan membuka mode dengar, urutan kode berikutnya ditelan
 * (fungsi asli tombol mati), dan setiap tombol yang DOWN-nya ditelan ikut ditelan UP/ulang-nya supaya tidak bocor (mis. B yang akan menjadi Kembali).
 * Satu panggilan [onKey] per event; pemanggil menelan event bila [Outcome.swallow] true.
 */
class VaultKeyRouter(private val vault: VaultController) {
    data class Outcome(val swallow: Boolean, val chord: Boolean = false, val entry: VaultController.Entry = VaultController.Entry.NONE)

    private val held = HashMap<Int, Long>()   // kode tombol -> waktu DOWN yang ditelan

    private fun isHeld(code: Int, now: Long): Boolean {
        val t = held[code] ?: return false
        if (now - t > HOLD_EXPIRY_MS) { held.remove(code); return false }   // UP yang tidak pernah datang tidak boleh menelan tombol selamanya
        return true
    }

    fun reset() = held.clear()

    fun onKey(code: Int, down: Boolean, repeat: Int, now: Long): Outcome {
        if (isHeld(code, now)) {
            if (!down) held.remove(code)
            return Outcome(true)
        }
        val chordKey = when (code) {
            PadKeyCodes.BUTTON_START -> ChordDetector.Key.START
            PadKeyCodes.BUTTON_SELECT -> ChordDetector.Key.SELECT
            else -> null
        }
        if (chordKey != null && repeat == 0 && vault.onChordKey(chordKey, down, now)) {
            held[PadKeyCodes.BUTTON_START] = now
            held[PadKeyCodes.BUTTON_SELECT] = now
            return Outcome(true, chord = true)
        }
        if (!vault.isListening(now)) return Outcome(false)
        // mode dengar: semua tombol ditelan; hanya DOWN pertama yang dinilai
        if (down && repeat == 0) {
            held[code] = now
            val pk = PadKeyCodes.toPadKey(code)
            if (pk == null) { vault.cancelListening(); return Outcome(true) }
            val out = vault.onPadKey(pk, now)
            return Outcome(true, entry = out.entry)
        }
        return Outcome(true)
    }

    companion object {
        const val HOLD_EXPIRY_MS = 30_000L
    }
}
