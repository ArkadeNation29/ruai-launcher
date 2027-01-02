package dev.nat.hub.ui

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nat.hub.R
import dev.nat.hub.core.FilterNav
import dev.nat.hub.core.Selection
import dev.nat.hub.core.Status
import dev.nat.hub.platformName

@Composable
private fun statusLabel(s: Status): String = stringResource(
    when (s) {
        Status.NOT_PLAYED -> R.string.status_not_played
        Status.ONGOING -> R.string.status_ongoing
        Status.FINISHED -> R.string.status_finished
    },
)

/** Tag umum bisa berupa tag kustom atau kunci status ("status:finished"). */
@Composable
private fun tagLabel(key: String): String {
    val s = Status.values().firstOrNull { it.key == key }
    return if (s != null) statusLabel(s) else key
}

/** Filter sebagai baris pill: "Semua" mengatur ulang, sisanya bisa dipilih lebih dari satu. Di layar lebar membungkus. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CollectionBar(
    selection: Selection,
    platforms: List<String>,
    tags: List<String>,
    statuses: List<Status>,
    hasUntagged: Boolean,
    wide: Boolean,
    hasEmulators: Boolean,
    onChange: (Selection) -> Unit,
) {
    val pills = ArrayList<Triple<String, Boolean, () -> Unit>>()
    pills += Triple(stringResource(R.string.filter_all), FilterNav.count(selection) == 0) { onChange(Selection()) }
    for (id in platforms) {
        pills += Triple(platformName(id), id in selection.platforms) { onChange(selection.copy(platforms = selection.platforms.toggled(id))) }
    }
    if (hasEmulators) {
        pills += Triple(stringResource(R.string.filter_emulator), EmuApps.KEY in selection.tags) {
            onChange(selection.copy(tags = selection.tags.toggled(EmuApps.KEY)))
        }
    }
    if (hasUntagged) {
        pills += Triple(stringResource(R.string.filter_untagged), selection.includeUntagged) {
            onChange(selection.copy(includeUntagged = !selection.includeUntagged))
        }
    }
    for ((key, label) in statuses.map { it.key to statusLabel(it) } + tags.map { it to it }) {
        pills += Triple(label, key in selection.tags) { onChange(selection.copy(tags = selection.tags.toggled(key))) }
    }
    val chip: @Composable (Triple<String, Boolean, () -> Unit>) -> Unit = { (label, on, tap) ->
        androidx.compose.material3.FilterChip(selected = on, onClick = tap, label = { Text(label) })
    }
    if (wide) {
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = Space.sm), horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) { pills.forEach { chip(it) } }
    } else {
        androidx.compose.foundation.lazy.LazyRow(
            Modifier.fillMaxWidth().padding(bottom = Space.sm).height(36.dp), horizontalArrangement = Arrangement.spacedBy(Space.sm),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Space.sm),
        ) { items(pills.size) { chip(pills[it]) } }
    }
}

private fun Set<String>.toggled(x: String): Set<String> = if (x in this) this - x else this + x

/** Pemisah grup per platform: nama, jumlah game, garis. */
@Composable
fun GroupHeader(title: String, count: Int) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = Space.sm, end = Space.sm, top = Space.lg, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
        Spacer(Modifier.width(Space.sm))
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        Spacer(Modifier.width(Space.md))
        HorizontalDivider(Modifier.weight(1f), color = cs.outlineVariant)
    }
}
