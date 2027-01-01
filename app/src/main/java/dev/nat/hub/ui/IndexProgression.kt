package dev.nat.hub.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nat.hub.Game
import dev.nat.hub.R
import dev.nat.hub.Store
import dev.nat.hub.core.IndexLogic
import dev.nat.hub.core.ProgressLogic
import dev.nat.hub.core.Selection
import dev.nat.hub.core.Status
import dev.nat.hub.core.StatusLogic
import dev.nat.hub.platformName

/**
 * Ikon platform sementara (Material). Ganti isi fungsi ini saat 12 SVG ikon platform dari Nat siap —
 * satu-satunya tempat yang perlu diubah untuk kartu Index Games.
 */
private fun platformIcon(id: String): ImageVector = when (id) {
    "android" -> Icons.Outlined.Android
    "j2me" -> Icons.Outlined.Smartphone
    else -> Icons.Outlined.SportsEsports
}

/** F2.5 — dua kartu bawah Dashboard (mock): Index Games dan Progression, sama tinggi. Seluruh koleksi yang terlihat, tidak bergantung bulan. */
@Composable
fun IndexProgressionRow(games: List<Game>, store: Store, onFilter: (Selection) -> Unit, modifier: Modifier = Modifier) {
    val stats = remember(games) { IndexLogic.of(games.map { it.platform }) }
    val progress = remember(games) { ProgressLogic.of(games.map { StatusLogic.effective(store.manualStatus(it.id), store.everOpened(it)) }) }
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
        IndexCard(stats.total, stats.rows.map { it.platform to it.count }, stats.other, onFilter, Modifier.weight(1f).fillMaxHeight())
        ProgressCard(progress.finished, progress.ongoing, progress.notPlayed, onFilter, Modifier.weight(1f).fillMaxHeight())
    }
}

/** Baris yang bisa diketuk (D6/D7) bila [onClick] tidak null; tinggi sentuh minimum 48dp. */
@Composable
private fun TapRow(onClick: (() -> Unit)?, content: @Composable RowScope.() -> Unit) {
    val base = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
    val m = if (onClick != null) base.clickable(onClick = onClick) else base
    Row(m.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) { content() }
}

@Composable
private fun CardFrame(title: String, modifier: Modifier, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(Radius.xl), color = cs.surfaceContainer, modifier = modifier) {
        Column(Modifier.padding(Space.xl)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(Space.sm))
            content()
        }
    }
}

@Composable
private fun IndexCard(total: Int, rows: List<Pair<String, Int>>, other: Int, onFilter: (Selection) -> Unit, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    CardFrame(stringResource(R.string.dashboard_index_title), modifier) {
        Text(pluralStringResource(R.plurals.dashboard_games_count, total, total), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(Space.md))
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            rows.forEach { (platform, count) ->
                TapRow(onClick = { onFilter(Selection(platforms = setOf(platform))) }) {
                    Icon(platformIcon(platform), contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(Space.sm))
                    Text(platformName(platform), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(count.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                }
            }
            if (other > 0) {
                TapRow(onClick = null) {
                    Spacer(Modifier.width(20.dp + Space.sm))
                    Text(stringResource(R.string.dashboard_index_other), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    Text(other.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                }
            }
        }
    }
}

@Composable
private fun ProgressCard(finished: Int, ongoing: Int, notPlayed: Int, onFilter: (Selection) -> Unit, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val all = finished + ongoing + notPlayed
    val parts = listOf(
        Triple(Status.FINISHED, finished, cs.primary) to R.string.st_finished,
        Triple(Status.ONGOING, ongoing, cs.tertiary) to R.string.st_ongoing,
        Triple(Status.NOT_PLAYED, notPlayed, cs.outlineVariant) to R.string.st_unplayed,
    )
    CardFrame(stringResource(R.string.dashboard_progress_title), modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ratio_done, finished, all), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.width(Space.sm))
            Row(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp))) {
                for ((part, _) in parts) {
                    if (part.second > 0) Spacer(Modifier.weight(part.second.toFloat()).fillMaxHeight().background(part.third))
                }
            }
        }
        Spacer(Modifier.height(Space.sm))
        for ((part, label) in parts) {
            val (status, count, color) = part
            TapRow(if (count > 0) ({ onFilter(Selection(tags = setOf(status.key))) }) else null) {
                Spacer(Modifier.size(8.dp).background(color, RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(Space.sm))
                Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(count.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}
