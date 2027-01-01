package dev.nat.hub.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.nat.hub.Game
import dev.nat.hub.R
import dev.nat.hub.Store
import dev.nat.hub.fmt
import dev.nat.hub.padKeys
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private class Record(val game: Game, val title: String, val total: Long, val last: Long)

/** Tahap 5 — semua game yang punya waktu main: total dan terakhir dimainkan, bisa dicari dan diurutkan. */
@Composable
fun DatabasePage(games: List<Game>, store: Store, coverRev: Int, onOpen: (Game) -> Unit, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(0) }   // 0 total, 1 terakhir dimainkan, 2 nama
    val all = remember(games) {
        games.filter { store.isVisible(it) && !store.isConcealed(it) }
            .map { Record(it, store.p.getString("n:${it.id}", null) ?: it.title, store.total(it), store.last(it)) }
            .filter { it.total > 0L }
    }
    val rows = remember(all, query, sort) {
        val found = all.filter { it.title.contains(query.trim(), ignoreCase = true) }
        when (sort) {
            0 -> found.sortedByDescending { it.total }
            1 -> found.sortedByDescending { it.last }
            else -> found.sortedBy { it.title.lowercase() }
        }
    }
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(locale) { DateTimeFormatter.ofPattern("d MMM yyyy", locale) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize().padKeys(), color = cs.surface) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = Space.lg)) {
                Row(Modifier.fillMaxWidth().padding(vertical = Space.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.db_title), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) }
                }
                Text(
                    stringResource(R.string.db_summary, all.size, fmt(all.sumOf { it.total })),
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                )
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth().padding(top = Space.sm), singleLine = true,
                    placeholder = { Text(stringResource(R.string.action_search)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    listOf(R.string.db_sort_total, R.string.db_sort_recent, R.string.db_sort_name).forEachIndexed { i, label ->
                        FilterChip(selected = sort == i, onClick = { sort = i }, label = { Text(stringResource(label)) })
                    }
                }
                if (rows.isEmpty()) {
                    Text(stringResource(R.string.db_empty), Modifier.padding(vertical = Space.lg), color = cs.onSurfaceVariant)
                }
                LazyColumn(Modifier.weight(1f)) {
                    items(rows, key = { it.game.id }) { r ->
                        val art = rememberTileArt(r.game, coverRev, false)
                        val pic = art.icon ?: art.cover ?: art.logo
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(r.game) }.padding(vertical = Space.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(cs.surfaceContainerHighest)) {
                                if (pic != null) Image(remember(pic) { pic.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = Space.md)) {
                                Text(r.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (r.last > 0L) {
                                    Text(
                                        stringResource(R.string.db_last, Instant.ofEpochMilli(r.last).atZone(ZoneId.systemDefault()).format(date)),
                                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(fmt(r.total), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
