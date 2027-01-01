package dev.nat.hub.ui

import android.util.Log
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import dev.nat.hub.core.SafeLoad

/**
 * U4 — satu-satunya tempat memilih font. F0–F1: font sistem (tidak ada font terbundel).
 * Spike Google Sans Flex: cukup ganti isi [load] (kembalikan FontFamily dari res/font); kalau
 * gagal dimuat, otomatis jatuh ke FontFamily.Default dan app tidak crash.
 */
object GameRackFonts {
    private fun load(): FontFamily? = null

    val family: FontFamily by lazy {
        SafeLoad.orFallback(
            fallback = FontFamily.Default,
            onError = { Log.w("GameRackFonts", "font gagal dimuat, pakai font sistem", it) },
            load = ::load,
        )
    }
}

/** Skala tipografi Material 3 dengan keluarga font dari token. Dengan font sistem, hasilnya identik dengan bawaan. */
fun typographyWith(family: FontFamily, base: Typography = Typography()): Typography = base.copy(
    displayLarge = base.displayLarge.copy(fontFamily = family),
    displayMedium = base.displayMedium.copy(fontFamily = family),
    displaySmall = base.displaySmall.copy(fontFamily = family),
    headlineLarge = base.headlineLarge.copy(fontFamily = family),
    headlineMedium = base.headlineMedium.copy(fontFamily = family),
    headlineSmall = base.headlineSmall.copy(fontFamily = family),
    titleLarge = base.titleLarge.copy(fontFamily = family),
    titleMedium = base.titleMedium.copy(fontFamily = family),
    titleSmall = base.titleSmall.copy(fontFamily = family),
    bodyLarge = base.bodyLarge.copy(fontFamily = family),
    bodyMedium = base.bodyMedium.copy(fontFamily = family),
    bodySmall = base.bodySmall.copy(fontFamily = family),
    labelLarge = base.labelLarge.copy(fontFamily = family),
    labelMedium = base.labelMedium.copy(fontFamily = family),
    labelSmall = base.labelSmall.copy(fontFamily = family),
)

val GameRackTypography: Typography by lazy { typographyWith(GameRackFonts.family) }
