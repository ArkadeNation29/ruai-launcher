package dev.nat.hub.ui

import androidx.compose.ui.unit.dp

/** Token radius. Nilai sama dengan HubShapes lama, jadi tampilan tidak berubah. */
object Radius {
    val xs = 8.dp
    val sm = 14.dp
    val md = 20.dp
    val lg = 28.dp
    val xl = 40.dp
}

/** Token jarak (kelipatan 4). Pakai ini di UI baru (F1+), bukan angka dp langsung. */
object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val huge = 32.dp
}

/** Ukuran sentuh minimum (Material). */
val MinTouchTarget = 48.dp
