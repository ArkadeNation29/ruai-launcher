package dev.nat.hub.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nat.hub.Game
import dev.nat.hub.R
import dev.nat.hub.Store
import dev.nat.hub.core.Initials
import dev.nat.hub.core.PodiumItem
import dev.nat.hub.core.PodiumLayout
import dev.nat.hub.core.ShapeId
import dev.nat.hub.core.ShapePicker
import dev.nat.hub.fmt

private const val PILL_ROOM = 20f      // ruang di bawah podium untuk pill waktu yang menimpa tepi bawah bentuk
private const val RING_FRACTION = 0.065f   // tebal cincin dibanding ukuran bentuk (mock: ±6,5%)
private const val COLUMN_GAP_EXTRA_DP = 16f // celah tambahan dalam kolom: pill waktu menjorok di bawah bentuk
private const val MIN_GAP_DP = 10f     // celah minimal antar lingkaran pembungkus (pill + lencana tidak saling menimpa)

/** F2.3 — kartu besar (mock): podium Top 4 di atas, panel total bulan di bawah. [ranked] = (game, waktu bulan) urut peringkat, maks 4. */
@Composable
fun TotalPodiumCard(
    totalText: String, ranked: List<Pair<Game, Long>>, store: Store, coverRev: Int,
    onOpen: (Game) -> Unit, onAllHistory: () -> Unit = {}, modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(Radius.xl), color = cs.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column {
            if (ranked.isNotEmpty()) {
                Box(Modifier.padding(start = Space.xl, end = Space.xl, top = Space.xl, bottom = Space.lg)) {
                    Podium(ranked, store, coverRev, onOpen)
                }
            }
            Surface(onClick = onAllHistory, color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(Space.xl), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(totalText, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.dashboard_total_label), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                    Box(
                        Modifier.size(56.dp).clip(GameShape(ShapeId.SOFT_BURST)).background(cs.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.SportsEsports, contentDescription = stringResource(R.string.db_title), tint = cs.onSurfaceVariant) }
                }
            }
        }
    }
}

/** Warna teks [fg] bila cukup kontras (≥ 4,5:1) di atas [bg]; bila tidak, [fallback]. */
private fun readable(fg: Color, bg: Color, fallback: Color): Color {
    val a = fg.luminance(); val b = bg.luminance()
    return if ((maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f) >= 4.5f) fg else fallback
}

@Composable
private fun Podium(ranked: List<Pair<Game, Long>>, store: Store, coverRev: Int, onOpen: (Game) -> Unit) {
    val shapes = remember(ranked.map { it.first.id }) { ShapePicker.pick(ranked.map { it.first.id }) }
    val factors = remember(shapes) { GameShapes.boundFactors(shapes) }
    // dibatasi 300dp dan ditaruh di tengah supaya kaskadenya rapat, tidak menempel ke tepi kartu
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    BoxWithConstraints(Modifier.widthIn(max = 300.dp).fillMaxWidth()) {
        val layout = remember(maxWidth.value, factors) { PodiumLayout.compute(maxWidth.value, ranked.size, factors, minGapDp = MIN_GAP_DP, columnGapExtraDp = COLUMN_GAP_EXTRA_DP) }
        Box(Modifier.fillMaxWidth().height((layout.height + PILL_ROOM).dp)) {
            layout.items.forEachIndexed { i, item ->
                PodiumBubble(item, ranked[i].first, ranked[i].second, shapes[i], store, coverRev, onOpen)
            }
        }
    }
    }
}

@Composable
private fun PodiumBubble(
    item: PodiumItem, game: Game, ms: Long, shapeId: ShapeId, store: Store, coverRev: Int, onOpen: (Game) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val roles = rememberGameRoles(game, store, coverRev)
    val art = rememberTileArt(game, coverRev, true)
    val shape = remember(shapeId) { GameShape(shapeId) }
    val container = roles?.container ?: cs.secondaryContainer
    val onContainer = roles?.onContainer ?: cs.onSecondaryContainer
    val ring = roles?.accent ?: cs.outline
    val textColor = readable(ring, container, onContainer)
    val onLeft = item.rank % 2 == 1
    val badge = "#${item.rank}"
    val timeText = fmt(ms)
    val inset = (item.size * RING_FRACTION).dp
    Box(
        Modifier.offset(x = (item.cx - item.size / 2f).dp, y = (item.cy - item.size / 2f).dp).size(item.size.dp),
    ) {
        // cincin tebal = bentuk penuh berwarna palet; gambar mengisi bentuk yang sama di dalamnya (tanpa latar yang terlihat)
        Box(Modifier.fillMaxSize().clip(shape).background(ring).clickable { onOpen(game) }) {
            Box(Modifier.fillMaxSize().padding(inset).clip(shape).background(container), contentAlignment = Alignment.Center) {
                val image = art.cover ?: art.icon ?: art.logo
                if (image != null) {
                    Image(image.asImageBitmap(), contentDescription = game.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(Initials.of(game.title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = onContainer)
                }
            }
        }
        Surface(
            shape = CircleShape, color = container, border = BorderStroke(2.dp, ring),
            modifier = Modifier.align(if (onLeft) Alignment.TopStart else Alignment.TopEnd)
                .offset(x = if (onLeft) (-Space.xs) else Space.xs, y = -Space.xs),
        ) {
            Text(badge, Modifier.padding(horizontal = Space.md, vertical = Space.xs), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = textColor)
        }
        Surface(
            shape = CircleShape, color = container, border = BorderStroke(2.dp, ring),
            modifier = Modifier.align(Alignment.BottomCenter).offset(y = Space.md),
        ) {
            Text(timeText, Modifier.padding(horizontal = Space.md, vertical = Space.xs), style = MaterialTheme.typography.labelLarge, color = textColor)
        }
    }
}
