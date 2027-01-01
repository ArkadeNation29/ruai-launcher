package dev.nat.hub

import dev.nat.hub.core.MissingLifecycle
import java.io.File

/**
 * S3 — kesehatan per sumber untuk satu scan: izin ada, folder terbaca, hasil tidak kosong.
 * Kunci: "app", "j2me", "emu:<id sumber>". Sumber tak sehat → entrinya tidak dihitung hilang dan tidak dihapus.
 */
fun missingHealth(storageOk: Boolean, appsScanned: Boolean, combined: List<Game>): Map<String, Boolean> {
    val out = HashMap<String, Boolean>()
    out["app"] = appsScanned && combined.any { it.kind == Kind.APP }
    out["j2me"] = MissingLifecycle.isHealthy(storageOk, File(Jl.ROOT).canRead(), combined.any { it.kind == Kind.J2ME })
    val emuReadable = File(Emu.ROM_ROOT).canRead()
    for (s in EMU_SOURCES) {
        out["emu:${s.id}"] = MissingLifecycle.isHealthy(storageOk, emuReadable, combined.any { it.kind == Kind.EMU && it.ref == s.id })
    }
    return out
}
