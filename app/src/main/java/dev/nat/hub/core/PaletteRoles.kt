package dev.nat.hub.core

/** Peran warna turunan dari benih (semua 0xRRGGBB). */
data class Roles(val container: Int, val onContainer: Int, val outline: Int, val accent: Int)

/**
 * H6 — menurunkan peran dari warna benih saat dipakai (tidak disimpan). Koreksi kontras otomatis:
 * teks (onContainer) >= 4,5:1 terhadap container; outline dan aksen >= 3:1 terhadap [surface] (latar).
 */
object PaletteRoles {
    fun derive(seed: Int, dark: Boolean, surface: Int): Roles {
        val hsl = ColorMath.toHsl(seed)
        val h = hsl.h
        val s = hsl.s.coerceIn(0.35, 0.85)
        val container: Int
        val onContainerRaw: Int
        val accentRaw: Int
        if (dark) {
            container = ColorMath.fromHsl(h, minOf(s, 0.45), 0.22)
            onContainerRaw = ColorMath.fromHsl(h, s, 0.88)
            accentRaw = ColorMath.fromHsl(h, s, 0.65)
        } else {
            container = ColorMath.fromHsl(h, minOf(s, 0.55), 0.88)
            onContainerRaw = ColorMath.fromHsl(h, s, 0.18)
            accentRaw = ColorMath.fromHsl(h, s, 0.38)
        }
        val onContainer = ContrastLogic.text(onContainerRaw, container)
        val accent = ContrastLogic.ring(accentRaw, surface)
        return Roles(container = container, onContainer = onContainer, outline = accent, accent = accent)
    }
}
