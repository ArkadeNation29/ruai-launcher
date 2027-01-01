package dev.nat.hub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nat.hub.Covers
import dev.nat.hub.Game
import dev.nat.hub.PLATFORMS
import dev.nat.hub.R
import dev.nat.hub.Store
import dev.nat.hub.Thumbs
import dev.nat.hub.core.CoverFilter
import dev.nat.hub.core.CoverItem
import dev.nat.hub.core.CoverLogic
import dev.nat.hub.core.CoverRowState
import dev.nat.hub.platformName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * F4.3 — halaman Unduh cover (menggantikan dialog pencocokan massal): daftar game emulator dengan ikon saat ini, platform (ketuk untuk mengoreksi), dan status;
 * tombol mengunduh semua yang belum punya cover; ketuk baris untuk memilih cover sendiri lewat dialog yang sudah ada ([onOpen]).
 */
@Composable
fun CoverPage(games: List<Game>, store: Store, rev: Int, coverRev: Int, onChange: () -> Unit, onOpen: (Game) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val states = remember { mutableStateMapOf<String, CoverRowState>() }
    var filter by rememberSaveable { mutableStateOf(CoverFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var done by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var job by remember { mutableStateOf<Job?>(null) }

    val items = remember(games, coverRev, rev, states.toMap()) {
        games.map { g -> CoverItem(g.id, g.title, Covers.has(ctx, g.id), states[g.id]) }
    }
    val byId = remember(games) { games.associateBy { it.id } }
    val shown = remember(items, filter, query) { CoverLogic.apply(items, filter, query) }
    val counts = remember(items) { CoverLogic.counts(items) }
    val todo = remember(items) { CoverLogic.todo(items) }

    fun start() {
        val list = todo.mapNotNull { byId[it.id] }
        if (list.isEmpty() || running) return
        running = true; done = 0; total = list.size
        list.forEach { states.remove(it.id) }
        job = scope.launch {
            for (g in list) {
                if (!isActive) break
                states[g.id] = CoverRowState.WORKING
                val ok = withContext(Dispatchers.IO) {
                    val hit = Thumbs.autoPick(ctx, g)
                    if (hit == null) false else {
                        val (cand, assets) = hit
                        val b = assets.first?.let { Covers.saveBytes(ctx, g.id, it) } ?: false
                        val l = assets.second?.let { Covers.saveLogoBytes(ctx, g.id, it) } ?: false
                        if (b || l) { store.setPlatformRaw(g.id, cand.platform.id); true } else false
                    }
                }
                states[g.id] = if (ok) CoverRowState.FOUND else CoverRowState.NOT_FOUND
                done++
                if (ok && done % 5 == 0) onChange()
            }
            running = false
            onChange()
        }
    }

    Column(modifier.padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.settings_cover_title), Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
        )
        Text(stringResource(R.string.cover_hint), Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        if (running) {
            OutlinedButton(onClick = { job?.cancel(); running = false; onChange() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cover_stop)) }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { if (total == 0) 0f else done.toFloat() / total }, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.cover_progress, done, total), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        } else {
            Button(onClick = { start() }, enabled = todo.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cover_download_missing, todo.size))
            }
            val (found, notFound) = CoverLogic.summary(items)
            if (found + notFound > 0) {
                Text(stringResource(R.string.cover_done_summary, found, notFound), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        TextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.settings_clear)) } },
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = cs.surfaceContainerHigh, unfocusedContainerColor = cs.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CoverFilter.values().forEach { f ->
                val label = stringResource(when (f) { CoverFilter.ALL -> R.string.manage_filter_all; CoverFilter.MISSING -> R.string.cover_filter_missing; CoverFilter.NOT_FOUND -> R.string.cover_st_notfound })
                val chipText = "$label ${counts[f] ?: 0}"
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(chipText) }, shape = CircleShape)
            }
        }
        if (shown.isEmpty()) {
            Text(stringResource(R.string.cover_empty), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { row -> row.id }) { row ->
                val g = byId[row.id]
                if (g != null) CoverRow(g, store, coverRev, row, onOpen = { onOpen(g) }, onPlatform = { v -> store.setPlatformRaw(g.id, v); onChange() })
            }
        }
    }
}

@Composable
private fun CoverRow(g: Game, store: Store, coverRev: Int, row: CoverItem, onOpen: () -> Unit, onPlatform: (String?) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val platform = store.platformOf(g)
    val platformLabel = platform?.let { platformName(it) } ?: stringResource(R.string.cover_platform_none)
    val status = when (row.state) {
        CoverRowState.WORKING -> stringResource(R.string.cover_st_working)
        CoverRowState.FOUND -> stringResource(R.string.cover_st_found)
        CoverRowState.NOT_FOUND -> stringResource(R.string.cover_st_notfound)
        null -> stringResource(if (row.hasCover) R.string.cover_st_has else R.string.cover_st_missing)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).clickable(onClick = onOpen).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameIconBox(g, coverRev, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(g.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status, style = MaterialTheme.typography.bodySmall, color = if (row.hasCover) cs.primary else cs.onSurfaceVariant)
        }
        Box {
            AssistChip(onClick = { menu = true }, label = { Text(platformLabel, maxLines = 1) }, shape = CircleShape)
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.cover_platform_auto)) }, onClick = { menu = false; onPlatform(null) })
                DropdownMenuItem(text = { Text(stringResource(R.string.cover_platform_none)) }, onClick = { menu = false; onPlatform("-") })
                PLATFORMS.filter { it.sys != null }.forEach { p ->
                    DropdownMenuItem(text = { Text(p.name) }, onClick = { menu = false; onPlatform(p.id) })
                }
            }
        }
    }
}
