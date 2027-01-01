package dev.nat.hub.core

import java.security.SecureRandom

/** Hash bergaram (PIN atau kode pemulihan); bentuk mentahnya tidak pernah disimpan. */
data class PinRecord(val salt: String, val hash: String)

/** Konfigurasi Brankas yang disimpan. [pin] == null berarti PIN mati (bawaan). Kode pemulihan hanya ada bersama PIN. */
data class VaultConfig(
    val tapCount: Int = VaultDefaults.TAP_COUNT,
    val padCode: List<PadKey> = VaultDefaults.PAD_CODE,
    val pin: PinRecord? = null,
    val recovery: PinRecord? = null,
) {
    val pinEnabled: Boolean get() = pin != null

    /** Menormalkan data dari penyimpanan: jumlah ketukan 3..7, kode gamepad valid, pemulihan hanya bila PIN aktif. */
    fun sanitized(): VaultConfig = copy(
        tapCount = tapCount.coerceIn(TAP_MIN, TAP_MAX),
        padCode = if (PadCode.isValid(padCode)) padCode else VaultDefaults.PAD_CODE,
        recovery = if (pin == null) null else recovery,
    )

    companion object {
        const val TAP_MIN = 3
        const val TAP_MAX = 7
    }
}

/**
 * S4b — pengendali Brankas (logika murni): menyatukan trigger ketuk, kombinasi Start+Select, urutan gamepad, PIN, kode pemulihan, batas percobaan,
 * dan sesi buka/kunci. UI hanya meneruskan peristiwa dengan waktu [now] (milidetik) dan menyimpan [config] serta [gate] setelah operasi yang mengubahnya.
 */
class VaultController(
    config: VaultConfig = VaultConfig(),
    val session: VaultSession = VaultSession(),
    gate: GateState = GateState(),
    private val random: SecureRandom = SecureRandom(),
) {
    enum class Entry { NONE, NEED_PIN, OPEN }
    enum class Result { OK, WRONG, LOCKED, NO_PIN }

    /** [consumed] = tombol ditelan (fungsi aslinya mati); [entry] = hasil bila urutan selesai. */
    data class PadOutcome(val consumed: Boolean, val entry: Entry = Entry.NONE)

    /** [remainingMs] > 0 bila input sedang terkunci. */
    data class Attempt(val result: Result, val remainingMs: Long = 0L)

    var config: VaultConfig = config.sanitized()
        private set
    var gate: GateState = gate
        private set

    private var tap = TapTrigger(this.config.tapCount)
    private var listener = PadListener(this.config.padCode)
    private val chord = ChordDetector()

    fun isOpen(now: Long): Boolean = session.isOpen(now)
    fun touch(now: Long) = session.touch(now)
    fun lock() = session.lock()
    fun screenOff() = session.screenOff()
    fun toBackground(now: Long) = session.toBackground(now)
    fun toForeground(now: Long) = session.toForeground(now)

    private fun entry(now: Long): Entry {
        if (session.isOpen(now)) { session.touch(now); return Entry.OPEN }
        if (config.pinEnabled) return Entry.NEED_PIN
        session.unlock(now)
        return Entry.OPEN
    }

    /** Ketukan pada judul "Home". */
    fun onTitleTap(now: Long): Entry = if (tap.tap(now)) entry(now) else Entry.NONE

    /** Start/Select ditekan atau dilepas (abaikan event tahan-berulang). true = kombinasi terdeteksi, mode dengar mulai (beri getar singkat). */
    fun onChordKey(k: ChordDetector.Key, down: Boolean, now: Long): Boolean {
        if (!down) { chord.up(k); return false }
        if (chord.down(k, now)) { listener.begin(now); return true }
        return false
    }

    /** Selama true, pemanggil menelan SEMUA tombol gamepad. */
    fun isListening(now: Long): Boolean = listener.isActive(now)

    fun onPadKey(k: PadKey, now: Long): PadOutcome {
        val r = listener.key(k, now) ?: return PadOutcome(false)
        return when (r) {
            PadListener.Result.PROGRESS, PadListener.Result.FAIL -> PadOutcome(true)
            PadListener.Result.MATCH -> PadOutcome(true, entry(now))
        }
    }

    fun cancelListening() = listener.cancel()

    private fun attempt(ok: Boolean, now: Long): Attempt {
        gate = PinGate.after(gate, ok, now)
        if (ok) { session.unlock(now); return Attempt(Result.OK) }
        val rem = PinGate.remainingMs(gate, now)
        return Attempt(if (rem > 0) Result.LOCKED else Result.WRONG, rem)
    }

    fun submitPin(pin: String, now: Long): Attempt {
        val rec = config.pin ?: run { session.unlock(now); return Attempt(Result.NO_PIN) }
        if (!PinGate.canTry(gate, now)) return Attempt(Result.LOCKED, PinGate.remainingMs(gate, now))
        return attempt(PinLogic.verify(pin, rec.salt, rec.hash), now)
    }

    /** Kode pemulihan benar = PIN dimatikan dan Brankas terbuka. */
    fun submitRecovery(code: String, now: Long): Attempt {
        val rec = config.recovery ?: return Attempt(Result.WRONG)
        if (!PinGate.canTry(gate, now)) return Attempt(Result.LOCKED, PinGate.remainingMs(gate, now))
        val a = attempt(RecoveryCode.verify(code, rec.salt, rec.hash), now)
        if (a.result == Result.OK) config = config.copy(pin = null, recovery = null)
        return a
    }

    /** Mengaktifkan PIN (4-6 angka); mengembalikan kode pemulihan SEKALI TAMPIL, atau null bila format PIN salah. Pemanggil memastikan Brankas sedang terbuka. */
    fun enablePin(pin: String): String? {
        if (!PinLogic.isValidFormat(pin)) return null
        val pinSalt = PinLogic.newSalt(random)
        val code = RecoveryCode.generate(random)
        val recSalt = PinLogic.newSalt(random)
        config = config.copy(
            pin = PinRecord(pinSalt, PinLogic.hash(pin, pinSalt)),
            recovery = PinRecord(recSalt, RecoveryCode.hash(code, recSalt)),
        )
        gate = GateState()
        return code
    }

    fun disablePin() {
        config = config.copy(pin = null, recovery = null)
        gate = GateState()
    }

    /** Mengganti jumlah ketukan trigger (3..7); hitungan ketukan diulang. */
    fun setTapCount(n: Int) {
        config = config.copy(tapCount = n).sanitized()
        tap = TapTrigger(config.tapCount)
    }

    /** Mengganti kode urutan gamepad (3..8 tombol). false bila tidak valid (kode lama tetap). */
    fun setPadCode(code: List<PadKey>): Boolean {
        if (!PadCode.isValid(code)) return false
        config = config.copy(padCode = code)
        listener = PadListener(code)
        return true
    }
}
