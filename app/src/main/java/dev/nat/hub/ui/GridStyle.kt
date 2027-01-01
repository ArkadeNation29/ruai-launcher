package dev.nat.hub.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

/** Preferensi grid yang dibaca langsung oleh tile. */
object GridPrefs {
    var names by mutableStateOf(true)
}

/** Cover buatan: ikon besar di tengah, bayangan ikon diperbesar di belakang. Latar warna dari tile. */
@Composable
fun GeneratedCover(icon: Bitmap, pixelArt: Boolean) {
    val image = remember(icon) { icon.asImageBitmap() }
    val quality = if (pixelArt) FilterQuality.None else FilterQuality.Medium
    val base = Modifier.fillMaxWidth(0.62f).aspectRatio(1f)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Image(
            image, null,
            base.graphicsLayer {
                scaleX = 2.3f; scaleY = 2.3f; alpha = 0.2f
                translationX = size.width * 0.45f; translationY = -size.height * 0.35f
            },
            contentScale = ContentScale.Fit, filterQuality = quality,
        )
        Image(image, null, base.clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Fit, filterQuality = quality)
    }
}
