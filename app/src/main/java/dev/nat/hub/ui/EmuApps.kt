package dev.nat.hub.ui

import android.content.SharedPreferences
import androidx.compose.runtime.*

/**
 * App emulator yang dikenali: disembunyikan dari "All" secara bawaan, dilihat lewat pill Emulator.
 * Dikenali tidak sama dengan didukung penuh (memanggil game hanya untuk daftar di Games.kt).
 * Pengguna bisa menandai atau membatalkan tanda lewat menu tekan-lama.
 */
object EmuApps {
    /** Kunci filter; bukan tag buatan pengguna. */
    const val KEY = "~emulator"
    private const val ON = "emuOn"
    private const val OFF = "emuOff"

    var show by mutableStateOf(false)
    var marked by mutableStateOf(emptySet<String>())
    var unmarked by mutableStateOf(emptySet<String>())

    private val PACKAGES = setOf(
        "com.PceEmu", "org.ppsspp.ppsspp", "org.ppsspp.ppssppgold", "org.dolphinemu.dolphinemu",
        "com.swordfish.lemuroid", "ru.woesss.j2meloader", "ru.playsoftware.j2meloader",
        "com.pockethle.app", "org.hyperhle.reborn.unofficial",
        "com.retroarch", "com.retroarch.aarch64", "com.dsemu.drastic", "me.magnum.melonds",
        "com.github.stenzek.duckstation", "xyz.aethersx2.android", "org.citra.citra_emu",
        "com.flycast.emulator", "io.recompiled.redream", "org.mupen64plusae.v3.fzurita", "org.scummvm.scummvm",
        "com.fastemulator.gba", "com.fastemulator.gbc", "com.explusalpha.Snes9xPlus", "com.explusalpha.GbaEmu",
    )

    fun load(p: SharedPreferences) {
        show = p.getBoolean("showEmu", false)
        marked = p.getStringSet(ON, emptySet())?.toSet() ?: emptySet()
        unmarked = p.getStringSet(OFF, emptySet())?.toSet() ?: emptySet()
    }

    /** Emulator tidak dilacak kecuali dinyalakan pengguna. Dibaca dari prefs agar benar juga sebelum UI memuat. */
    fun untracked(p: SharedPreferences, gameId: String): Boolean {
        if (!gameId.startsWith("app:")) return false
        val emu = gameId in (p.getStringSet(ON, emptySet()) ?: emptySet()) ||
            (gameId.removePrefix("app:") in PACKAGES && gameId !in (p.getStringSet(OFF, emptySet()) ?: emptySet()))
        return emu && gameId !in (p.getStringSet("emuTrack", emptySet()) ?: emptySet())
    }

    fun isEmulator(gameId: String): Boolean {
        if (!gameId.startsWith("app:")) return false
        return gameId in marked || (gameId.removePrefix("app:") in PACKAGES && gameId !in unmarked)
    }

    fun toggle(p: SharedPreferences, gameId: String) {
        if (isEmulator(gameId)) { marked = marked - gameId; unmarked = unmarked + gameId }
        else { unmarked = unmarked - gameId; marked = marked + gameId }
        p.edit().putStringSet(ON, marked).putStringSet(OFF, unmarked).apply()
    }
}
