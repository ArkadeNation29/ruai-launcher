package dev.nat.hub.ui

/**
 * Mode uji A/B kelancaran tile (hanya untuk pengukuran; default 0 = tampilan normal, tidak ada perubahan perilaku).
 * Diatur lewat: adb shell am start -n dev.nat.hub/.MainActivity --ei tilemode N
 *  0 = tile saat ini
 *  1 = tanpa klip luar 28dp; latar+border digambar tanpa klip, klip hanya untuk isi gambar
 *  2 = mode 1 + tanpa cincin border palet
 *  3 = mode 2 + tanpa graphicsLayer skala (tanpa animasi tekan/fokus)
 *  4 = tile minimal (kotak + judul): batas bawah biaya grid
 */
object TileDiet {
    @Volatile var mode: Int = 0
}
