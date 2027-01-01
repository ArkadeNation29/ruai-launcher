package dev.nat.hub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.nat.hub.R
import dev.nat.hub.core.MissingItem
import dev.nat.hub.core.SearchEntry
import dev.nat.hub.core.SettingsSearch

private class SettingRow(
    val key: String, val section: Int, val icon: ImageVector, val title: String, val subtitle: String,
    val keywords: String, val onClick: (() -> Unit)?,
)

/**
 * F4 — halaman Pengaturan (gaya daftar bersekat) dengan sub-halaman. Halaman akar: Tampilan; Pustaka (Kelola game, Unduh cover, Deteksi game); Tentang.
 * Sub-halaman "detect" = Deteksi game: status pemindaian + tombol Pindai sekarang + game yang perlu perhatian (hilang). Baris yang masih
 * berupa dialog (Tampilan, Kelola game, Unduh cover) memanggil dialog yang sudah ada di atas halaman ini; akan menjadi halaman sendiri bertahap.
 */
@Composable
fun SettingsScreen(
    missing: List<MissingItem>, versionName: String, scanning: Boolean, startPage: String,
    onClose: () -> Unit, onView: () -> Unit, onDetect: () -> Unit,
    manage: @Composable (Modifier, String?, (String?) -> Unit) -> Unit = { _, _, _ -> },
    backupBusy: Boolean = false, backupMessage: String? = null, onBackup: () -> Unit = {}, onRestore: () -> Unit = {},
    covers: @Composable (Modifier) -> Unit = { },
) {
    val cs = MaterialTheme.colorScheme
    var page by rememberSaveable { mutableStateOf(startPage) }
    var query by rememberSaveable { mutableStateOf("") }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }   // F4.2: game yang detailnya terbuka di halaman Kelola
    val back: () -> Unit = {
        if (page == PAGE_MANAGE && detailId != null) detailId = null
        else if (page != PAGE_ROOT) page = PAGE_ROOT else onClose()
    }
    val detectSub = if (missing.isEmpty()) stringResource(R.string.settings_detect_sub2)
    else pluralStringResource(R.plurals.settings_missing_count, missing.size, missing.size)
    val rows = listOf(
        SettingRow("view", 0, Icons.Outlined.Tune, stringResource(R.string.nav_view), stringResource(R.string.settings_view_sub), stringResource(R.string.kw_view), onView),
        SettingRow("manage", 1, Icons.Outlined.Visibility, stringResource(R.string.settings_row_manage), stringResource(R.string.settings_manage_sub), stringResource(R.string.kw_manage), { page = PAGE_MANAGE }),
        SettingRow("cover", 1, Icons.Outlined.Download, stringResource(R.string.settings_cover_title), stringResource(R.string.settings_cover_sub), stringResource(R.string.kw_cover), { page = PAGE_COVERS }),
        SettingRow(
            "detect", 1, Icons.Outlined.Refresh, stringResource(R.string.detect_games), detectSub,
            stringResource(R.string.kw_detect) + " " + stringResource(R.string.kw_missing), { page = PAGE_DETECT },
        ),
        SettingRow("backup", 2, Icons.Outlined.Backup, stringResource(R.string.settings_backup_title), stringResource(R.string.settings_backup_sub), stringResource(R.string.kw_backup), { page = PAGE_BACKUP }),
        SettingRow("version", 3, Icons.Outlined.Info, stringResource(R.string.settings_version), versionName, stringResource(R.string.kw_version), null),
    )
    val sectionNames = listOf(stringResource(R.string.settings_sec_display), stringResource(R.string.settings_sec_library), stringResource(R.string.settings_sec_data), stringResource(R.string.settings_sec_about))
    val matches = SettingsSearch.filter(rows.map { SearchEntry(it.key, it.title, it.subtitle, it.keywords) }, query).map { m -> rows.first { it.key == m.key } }

    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = cs.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                IconButton(onClick = back, Modifier.padding(start = 8.dp, top = 8.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_close))
                }
                if (page == PAGE_MANAGE) manage(Modifier.weight(1f).fillMaxWidth(), detailId, { detailId = it }) else if (page == PAGE_COVERS) covers(Modifier.weight(1f).fillMaxWidth()) else
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    if (page == PAGE_BACKUP) {
                        Text(
                            stringResource(R.string.settings_backup_title), Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
                        )
                        BackupPage(backupBusy, backupMessage, onBackup, onRestore)
                    } else if (page == PAGE_DETECT) {
                        Text(
                            stringResource(R.string.detect_games), Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
                        )
                        DetectPage(missing, scanning, onDetect)
                    } else {
                        Text(
                            stringResource(R.string.nav_settings), Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(12.dp))
                        TextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            placeholder = { Text(stringResource(R.string.settings_search_hint)) },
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
                        if (query.isBlank()) {
                            sectionNames.forEachIndexed { i, name ->
                                val inSection = rows.filter { it.section == i }
                                if (inSection.isNotEmpty()) {
                                    SectionLabel(name)
                                    SectionCard(inSection)
                                }
                            }
                        } else if (matches.isEmpty()) {
                            Text(
                                stringResource(R.string.settings_no_results, query.trim()), Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                            )
                        } else {
                            Spacer(Modifier.height(16.dp))
                            SectionCard(matches)
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

private const val PAGE_ROOT = "root"
private const val PAGE_DETECT = "detect"
private const val PAGE_MANAGE = "manage"
private const val PAGE_BACKUP = "backup"
private const val PAGE_COVERS = "covers"

/** Deteksi game: status pemindaian terakhir, tombol Pindai sekarang, dan game yang perlu perhatian (hilang dari perangkat). */
@Composable
private fun DetectPage(missing: List<MissingItem>, scanning: Boolean, onDetect: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val count = LibraryState.storage?.size ?: 0
    val status = when (LibraryState.infoKind) {
        1 -> stringResource(R.string.scan_info_index, count, LibraryState.infoLoadMs, LibraryState.infoVerifyMs)
        2 -> stringResource(R.string.scan_info_scan, count, LibraryState.infoScanMs)
        else -> stringResource(R.string.scan_info_none)
    }
    Surface(shape = RoundedCornerShape(Radius.lg), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(status, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onDetect, enabled = !scanning, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (scanning) R.string.detect_page_scanning else R.string.detect_page_scan))
            }
            if (scanning) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
    }
    SectionLabel(stringResource(R.string.detect_page_attention))
    Surface(shape = RoundedCornerShape(Radius.lg), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        if (missing.isEmpty()) {
            Text(
                stringResource(R.string.detect_page_all_found), Modifier.padding(20.dp),
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
            )
        } else {
            Column {
                missing.forEachIndexed { i, m ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 88.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerLowest), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Warning, contentDescription = null, tint = cs.onSurface)
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                pluralStringResource(R.plurals.missing_days, m.days, m.days),
                                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
    if (missing.isNotEmpty()) {
        Text(
            stringResource(R.string.dlg_missing_note), Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    val label = text.uppercase()
    Text(
        label, Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge, letterSpacing = 1.5.sp,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f), fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun SectionCard(rows: List<SettingRow>) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(Radius.lg), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column {
            rows.forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 88.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                SettingRowView(r)
            }
        }
    }
}

@Composable
private fun SettingRowView(r: SettingRow) {
    val cs = MaterialTheme.colorScheme
    val click = r.onClick
    Row(
        Modifier.fillMaxWidth().clickable(enabled = click != null) { click?.invoke() }.padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerLowest), contentAlignment = Alignment.Center) {
            Icon(r.icon, contentDescription = null, tint = cs.onSurface)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(r.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(r.subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 2)
        }
        if (click != null) Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
    }
}
