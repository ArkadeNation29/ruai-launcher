package dev.nat.hub.core

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** PIN Brankas (opsional, bawaan mati). Tidak pernah disimpan sebagai teks: hanya hash PBKDF2 bergaram. Ini kunci privasi, bukan keamanan tingkat tinggi. */
object PinLogic {
    const val PIN_MIN = 4
    const val PIN_MAX = 6
    private const val ITERATIONS = 10_000
    private const val KEY_BITS = 256

    fun isValidFormat(pin: String): Boolean = pin.length in PIN_MIN..PIN_MAX && pin.all { it in '0'..'9' }

    fun newSalt(random: SecureRandom = SecureRandom()): String {
        val b = ByteArray(16)
        random.nextBytes(b)
        return toHex(b)
    }

    fun hash(secret: String, saltHex: String): String {
        val spec = PBEKeySpec(secret.toCharArray(), fromHex(saltHex), ITERATIONS, KEY_BITS)
        return toHex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
    }

    fun verify(secret: String, saltHex: String, hashHex: String): Boolean =
        MessageDigest.isEqual(hash(secret, saltHex).toByteArray(), hashHex.toByteArray())

    private fun toHex(b: ByteArray): String = b.joinToString("") { "%02x".format(it) }
    private fun fromHex(s: String): ByteArray = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}

/** Kode pemulihan sekali tampil saat PIN diaktifkan; memasukkannya menonaktifkan PIN (untuk lupa PIN). Hanya hash-nya yang disimpan. */
object RecoveryCode {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"   // tanpa I, O, 0, 1 agar tidak salah baca

    /** Bentuk "XXXXX-XXXXX". */
    fun generate(random: SecureRandom = SecureRandom()): String {
        val raw = (1..10).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")
        return raw.substring(0, 5) + "-" + raw.substring(5)
    }

    /** Huruf besar, tanpa tanda hubung/spasi; karakter di luar alfabet dibuang. */
    fun normalize(text: String): String = text.uppercase().filter { it in ALPHABET }

    fun hash(code: String, saltHex: String): String = PinLogic.hash(normalize(code), saltHex)
    fun verify(code: String, saltHex: String, hashHex: String): Boolean = PinLogic.verify(normalize(code), saltHex, hashHex)
}

/** Batas percobaan PIN: [MAX_FAILS] salah berturut-turut mengunci input selama [LOCKOUT_MS]. */
data class GateState(val fails: Int = 0, val lockedUntilMs: Long = 0L)

object PinGate {
    const val MAX_FAILS = 5
    const val LOCKOUT_MS = 30_000L

    fun canTry(s: GateState, nowMs: Long): Boolean = nowMs >= s.lockedUntilMs
    fun remainingMs(s: GateState, nowMs: Long): Long = maxOf(0L, s.lockedUntilMs - nowMs)

    fun after(s: GateState, ok: Boolean, nowMs: Long): GateState {
        if (ok) return GateState()
        val f = s.fails + 1
        return if (f >= MAX_FAILS) GateState(0, nowMs + LOCKOUT_MS) else GateState(f, s.lockedUntilMs)
    }
}
