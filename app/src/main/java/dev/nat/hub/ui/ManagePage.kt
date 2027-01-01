package dev.nat.hub.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Image as ImageIcon
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nat.hub.Game
import dev.nat.hub.Kind
import dev.nat.hub.R
import dev.nat.hub.Store
import dev.nat.hub.core.Initials
import dev.nat.hub.core.ManageBadge
import dev.nat.hub.core.ManageFilter
import dev.nat.hub.core.ManageItem
import dev.nat.hub.core.ManageLogic
import dev.nat.hub.core.Status
import dev.nat.hub.core.Tracking
import dev.nat.hub.fmt
import dev.nat.hub.padKeys
import dev.nat.hub.platformName

/** Aksi pada satu game; dialog konfirmasinya hidup di MainActivity (sama dengan menu tekan-tahan di Home). */
class ManageActions(
    val onChange: () -> Unit, val onResetAll: () -> Unit,
    val onRename: (Game) -> Unit, val onTags: (Game) -> Unit, val onPickCover: (Game) -> Unit,
    val onIgnore: (Game) -> Unit, val onRemove: (Game) -> Unit, val onResetTime: (Game) -> Unit,
    val onConceal: (Game) -> Unit = {},
)

/**
 * F4.2 — Kelola game: daftar game terdeteksi (ikon besar, penanda Baru/Diabaikan/Dikeluarkan, saringan, cari) dan halaman detail per game.
 * [detailId] dan [onDetail] dipegang pemanggil supaya tombol kembali Pengaturan menutup detail dulu.
 */
@Composable
fun ManagePage(
    games: List<Game>, store: Store, rev: Int, coverRev: Int,
    detailId: String?, onDetail: (String?) -> Unit, actions: ManageActions, modifier: Modifier = Modifier,
) {
    val game = detailId?.let { id -> games.firstOrNull { it.id == id } }
    if (game != null) ManageDetail(game, store, rev, coverRev, actions, modifier)
    else ManageList(games, store, rev, coverRev, onDetail, actions, modifier)
}

@Composable
private fun ManageList(
    games: List<Game>, store: Store, rev: Int, coverRev: Int, onDetail: (String?) -> Unit, actions: ManageActions, modifier: Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ManageFilter.ALL) }
    var auto by remember(rev) { mutableStateOf(store.autoHide) }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    val byId = remember(games) { games.associateBy { it.id } }
    val items = remember(games, rev) {
        games.map { g ->
            ManageItem(
                g.id, g.title, store.tracking(g), store.isPending(g), g.kind.ordinal * 2 + (if (g.isGameCategory) 0 else 1),
                nonGameApp = g.kind == Kind.APP && !g.isGameCategory,
            )
        }
    }
    val shown = remember(items, filter, query) { ManageLogic.apply(items, filter, query) }
    val counts = remember(items) { ManageLogic.counts(items) }
    val apps = remember(games, rev) { items.filter { byId[it.id]?.kind == Kind.APP } }   // kandidat pemilih Tambah aplikasi

    Box(modifier) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.manage_title), Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
        )
        TextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.settings_clear))
                }
            },
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = cs.surfaceContainerHigh, unfocusedContainerColor = cs.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ManageFilter.values().forEach { f ->
                FilterChip(
                    selected = filter == f, onClick = { filter = f },
                    label = { Text(filterLabel(f) + " " + (counts[f] ?: 0)) }, shape = CircleShape,
                )
            }
        }
        LazyColumn(Modifier.weight(1f)) {
            item(key = "auto") {
                Surface(shape = RoundedCornerShape(Radius.lg), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.manage_autohide), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.manage_autohide_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        Switch(checked = auto, onCheckedChange = { auto = it; store.setAutoHide(it, games); actions.onChange() })
                    }
                }
            }
            if (shown.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.manage_empty), Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    )
                }
            }
            items(shown, key = { row -> row.id }) { row ->
                val g = byId[row.id]
                if (g != null) ManageRow(g, store, rev, coverRev, ManageLogic.badge(row.tracking, row.pending)) { onDetail(g.id) }
            }
            item(key = "reset") {
                TextButton(onClick = actions.onResetAll, modifier = Modifier.padding(top = 8.dp, bottom = 96.dp)) {
                    Text(stringResource(R.string.action_reset_time))
                }
            }
        }
    }
    FloatingActionButton(onClick = { showAdd = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
        Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.manage_add_app_title))
    }
    if (showAdd) {
        AddAppDialog(apps, byId, coverRev, onAdd = { g -> store.setVisible(g, true); actions.onChange() }, onClose = { showAdd = false })
    }
    }   // akhir Box
}

/** F4.2b — Tambah aplikasi: semua aplikasi terpasang yang belum terdaftar (termasuk non-game seperti menggambar/mengedit); ketuk untuk mendaftarkan dan melacak. */
@Composable
private fun AddAppDialog(candidates: List<ManageItem>, byId: Map<String, Game>, coverRev: Int, onAdd: (Game) -> Unit, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var q by remember { mutableStateOf("") }
    val list = remember(candidates, q) { ManageLogic.addable(candidates, q) }
    AlertDialog(
        modifier = Modifier.padKeys(),
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_done)) } },
        title = { Text(stringResource(R.string.manage_add_app_title)) },
        text = {
            Column {
                Text(stringResource(R.string.manage_add_app_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_hint)) }, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                if (list.isEmpty()) {
                    Text(stringResource(R.string.manage_add_none), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                } else {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(list, key = { row -> row.id }) { row ->
                            val g = byId[row.id]
                            if (g != null) {
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).clickable { onAdd(g) }.padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GameIconBox(g, coverRev, 40.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(g.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(g.ref, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun filterLabel(f: ManageFilter): String = stringResource(
    when (f) {
        ManageFilter.ALL -> R.string.manage_filter_all
        ManageFilter.NEW -> R.string.manage_badge_new
        ManageFilter.IGNORED -> R.string.manage_badge_ignored
        ManageFilter.REMOVED -> R.string.manage_badge_removed
    },
)

@Composable
private fun kindLabel(g: Game): String = when (g.kind) {
    Kind.J2ME -> "J2ME"
    Kind.EMU -> g.sourceName
    Kind.APP -> stringResource(R.string.manage_kind_app)
}

@Composable
private fun ManageRow(g: Game, store: Store, rev: Int, coverRev: Int, badge: ManageBadge?, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ms = remember(g.id, rev) { store.total(g) }
    val place = g.platform?.let { platformName(it) } ?: kindLabel(g)
    val time = if (ms > 0) fmt(ms) else stringResource(R.string.status_not_played)
    val sub = "$place · $time"
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameIconBox(g, coverRev, 56.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (badge != null) {
            BadgeChip(badge)
            Spacer(Modifier.width(8.dp))
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
    }
}

@Composable
private fun BadgeChip(b: ManageBadge) {
    val cs = MaterialTheme.colorScheme
    val bg = when (b) {
        ManageBadge.NEW -> cs.primaryContainer
        ManageBadge.IGNORED -> cs.surfaceContainerHighest
        ManageBadge.REMOVED -> cs.errorContainer
    }
    val fg = when (b) {
        ManageBadge.NEW -> cs.onPrimaryContainer
        ManageBadge.IGNORED -> cs.onSurfaceVariant
        ManageBadge.REMOVED -> cs.onErrorContainer
    }
    Surface(shape = CircleShape, color = bg) {
        Text(
            stringResource(
                when (b) {
                    ManageBadge.NEW -> R.string.manage_badge_new
                    ManageBadge.IGNORED -> R.string.manage_badge_ignored
                    ManageBadge.REMOVED -> R.string.manage_badge_removed
                },
            ),
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = fg,
        )
    }
}

/** Ikon game untuk daftar/detail: cover, logo, ikon, lalu inisial (urutan sama dengan tile Home). */
@Composable
internal fun GameIconBox(g: Game, coverRev: Int, size: Dp) {
    val cs = MaterialTheme.colorScheme
    val art = rememberTileArt(g, coverRev, false)
    Box(Modifier.size(size).clip(RoundedCornerShape(Radius.sm)).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        val cover = art.cover
        val logo = art.logo
        val icon = art.icon
        when {
            !art.ready -> Unit
            cover != null -> Image(
                bitmap = remember(cover) { cover.asImageBitmap() }, contentDescription = null,
                modifier = Modifier.size(size), contentScale = ContentScale.Crop,
            )
            logo != null -> Image(
                bitmap = remember(logo) { logo.asImageBitmap() }, contentDescription = null,
                modifier = Modifier.size(size).padding(6.dp), contentScale = ContentScale.Fit,
            )
            icon != null -> Image(
                bitmap = remember(icon) { icon.asImageBitmap() }, contentDescription = null,
                modifier = Modifier.size(size), contentScale = ContentScale.Fit,
                filterQuality = if (g.kind == Kind.J2ME) FilterQuality.None else FilterQuality.Medium,
            )
            else -> Text(Initials.of(g.title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun ManageDetail(g: Game, store: Store, rev: Int, coverRev: Int, a: ManageActions, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val tracking = remember(g.id, rev) { store.tracking(g) }
    val manual = remember(g.id, rev) { store.manualStatus(g.id) }
    val pending = remember(g.id, rev) { store.isPending(g) }
    val ms = remember(g.id, rev) { store.total(g) }
    val place = g.platform?.let { platformName(it) } ?: kindLabel(g)
    val time = if (ms > 0) fmt(ms) else stringResource(R.string.status_not_played)
    val sub = "$place · $time"

    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            GameIconBox(g, coverRev, 88.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(g.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
        }
        if (tracking == Tracking.REMOVED) {
            Surface(shape = RoundedCornerShape(Radius.lg), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        stringResource(if (pending) R.string.manage_pending_note else R.string.manage_removed_note),
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { store.setVisible(g, true); a.onChange() }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.manage_add_back))
                    }
                }
            }
        } else {
            DetailLabel(stringResource(R.string.manage_sec_tracking))
            Surface(shape = RoundedCornerShape(Radius.lg), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.manage_track_switch), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.manage_track_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        Switch(
                            checked = tracking == Tracking.TRACKED,
                            onCheckedChange = { on -> if (on) { store.setIgnored(g, false); a.onChange() } else a.onIgnore(g) },
                        )
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(stringResource(R.string.manage_status), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusChip(stringResource(R.string.status_auto), manual == null) { store.setManualStatus(g.id, null); a.onChange() }
                            StatusChip(stringResource(R.string.status_not_played), manual == Status.NOT_PLAYED) { store.setManualStatus(g.id, Status.NOT_PLAYED); a.onChange() }
                            StatusChip(stringResource(R.string.status_ongoing), manual == Status.ONGOING) { store.setManualStatus(g.id, Status.ONGOING); a.onChange() }
                            StatusChip(stringResource(R.string.status_finished), manual == Status.FINISHED) { store.setManualStatus(g.id, Status.FINISHED); a.onChange() }
                        }
                    }
                }
            }
            DetailLabel(stringResource(R.string.manage_sec_edit))
            Surface(shape = RoundedCornerShape(Radius.lg), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column {
                    ActionRow(Icons.Outlined.Edit, stringResource(R.string.menu_rename)) { a.onRename(g) }
                    HorizontalDivider(Modifier.padding(start = 64.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                    ActionRow(Icons.Outlined.Tune, stringResource(R.string.menu_tags)) { a.onTags(g) }
                    HorizontalDivider(Modifier.padding(start = 64.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                    ActionRow(Icons.Outlined.ImageIcon, stringResource(R.string.menu_change_cover)) { a.onPickCover(g) }
                }
            }
            DetailLabel(stringResource(R.string.manage_sec_data))
            Surface(shape = RoundedCornerShape(Radius.lg), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column {
                    ActionRow(Icons.Outlined.Delete, stringResource(R.string.action_reset_time)) { a.onResetTime(g) }
                    HorizontalDivider(Modifier.padding(start = 64.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                    ActionRow(Icons.Outlined.VisibilityOff, stringResource(R.string.menu_hide)) { a.onRemove(g) }
                    HorizontalDivider(Modifier.padding(start = 64.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                    ActionRow(Icons.Outlined.Lock, stringResource(R.string.menu_conceal)) { a.onConceal(g) }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun StatusChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) }, shape = CircleShape)
}

@Composable
private fun DetailLabel(text: String) {
    Text(
        text.uppercase(), Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge, letterSpacing = 1.5.sp,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f), fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = cs.onSurface)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
    }
}
