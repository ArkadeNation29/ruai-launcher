package dev.nat.hub

import android.content.Context
import dev.nat.hub.core.GateState
import dev.nat.hub.core.PadCode
import dev.nat.hub.core.PinRecord
import dev.nat.hub.core.VaultConfig
import dev.nat.hub.core.VaultDefaults

/**
 * S4b — penyimpanan konfigurasi Brankas (SharedPreferences "vault"). Hanya hash bergaram yang disimpan, tidak pernah PIN atau kode pemulihan mentah.
 * Waktu kunci percobaan PIN memakai jam dinding (System.currentTimeMillis) agar bertahan setelah app dimulai ulang.
 */
class VaultPrefs(ctx: Context) {
    private val p = ctx.applicationContext.getSharedPreferences("vault", Context.MODE_PRIVATE)

    private fun record(key: String): PinRecord? {
        val salt = p.getString("$key.salt", null)
        val hash = p.getString("$key.hash", null)
        return if (salt != null && hash != null) PinRecord(salt, hash) else null
    }

    fun load(): VaultConfig = VaultConfig(
        tapCount = p.getInt("tap", VaultDefaults.TAP_COUNT),
        padCode = PadCode.decode(p.getString("pad", null)) ?: VaultDefaults.PAD_CODE,
        pin = record("pin"),
        recovery = record("rec"),
    ).sanitized()

    fun save(c: VaultConfig) {
        p.edit().apply {
            putInt("tap", c.tapCount)
            putString("pad", PadCode.encode(c.padCode))
            for ((key, rec) in listOf("pin" to c.pin, "rec" to c.recovery)) {
                if (rec != null) { putString("$key.salt", rec.salt); putString("$key.hash", rec.hash) }
                else { remove("$key.salt"); remove("$key.hash") }
            }
        }.apply()
    }

    fun loadGate(): GateState = GateState(p.getInt("fails", 0), p.getLong("locked", 0L))
    fun saveGate(g: GateState) { p.edit().putInt("fails", g.fails).putLong("locked", g.lockedUntilMs).apply() }
}
