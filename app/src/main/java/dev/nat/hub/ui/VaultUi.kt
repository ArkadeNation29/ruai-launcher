package dev.nat.hub.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.nat.hub.Game
import dev.nat.hub.R
import dev.nat.hub.Store
import dev.nat.hub.core.Initials
import dev.nat.hub.core.PinLogic
import dev.nat.hub.core.RecoveryCode
import dev.nat.hub.core.VaultController
import dev.nat.hub.fmt

/** S4c — dialog PIN Brankas. Setelah beberapa kali salah dan bila ada kode pemulihan, muncul "Lupa PIN?" untuk memasukkan kode pemulihan (mematikan PIN). */
@Composable
fun PinDialog(
    fails: Int, hasRecovery: Boolean,
    onPin: (String) -> VaultController.Attempt,
    onRecovery: (String) -> VaultController.Attempt,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var recovery by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<VaultController.Attempt?>(null) }
    var failCount by remember { mutableStateOf(fails) }
    val valid = if (recovery) RecoveryCode.normalize(text).length == 10 else PinLogic.isValidFormat(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (recovery) R.string.recovery_title else R.string.pin_title)) },
        text = {
            Column {
                if (recovery) {
                    Text(stringResource(R.string.recovery_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Spacer(Modifier.size(8.dp))
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = if (recovery) v.take(12) else v.filter { it.isDigit() }.take(PinLogic.PIN_MAX) },
                    singleLine = true,
                    visualTransformation = if (recovery) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = if (recovery) KeyboardType.Ascii else KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                val r = result
                if (r != null && r.result != VaultController.Result.OK && r.result != VaultController.Result.NO_PIN) {
                    Text(
                        if (r.result == VaultController.Result.LOCKED) stringResource(R.string.pin_locked, (r.remainingMs + 999) / 1000)
                        else stringResource(R.string.pin_wrong),
                        color = cs.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (hasRecovery && !recovery && failCount >= 3) {
                    TextButton(onClick = { recovery = true; text = ""; result = null }) { Text(stringResource(R.string.pin_forgot)) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val a = if (recovery) onRecovery(text) else onPin(text)
                    result = a
                    if (a.result != VaultController.Result.OK && a.result != VaultController.Result.NO_PIN) { failCount++; text = "" }
                },
            ) { Text(stringResource(R.string.action_open)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * S4c — layar Brankas: daftar game rahasia (hanya yang disembunyikan), tap membuka, tekan-tahan membuka menu (buka, riwayat, tampilkan lagi).
 * [onTouch] dipanggil pada setiap sentuhan supaya hitungan idle Brankas diulang. [onBack] menutup layar (sesi tetap sampai idle); [onLock] mengunci sekarang.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VaultScreen(
    games: List<Game>, store: Store, rev: Int, coverRev: Int,
    onTouch: () -> Unit, onBack: () -> Unit, onLock: () -> Unit,
    onOpen: (Game) -> Unit, onHistory: (Game) -> Unit, onUnhide: (Game) -> Unit,
    onSettings: () -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = cs.background) {
            Column(
                Modifier.fillMaxSize().systemBarsPadding().pointerInput(Unit) {
                    awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); onTouch() } }
                },
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close)) }
                    Text(
                        stringResource(R.string.vault_title), Modifier.weight(1f).padding(start = 4.dp),
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.vault_settings_title)) }
                    IconButton(onClick = onLock) { Icon(Icons.Outlined.Lock, contentDescription = stringResource(R.string.vault_lock)) }
                }
                if (games.isEmpty()) {
                    Text(
                        stringResource(R.string.vault_empty), Modifier.padding(24.dp),
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    )
                }
                LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                    items(games, key = { g -> g.id }) { g ->
                        VaultRow(g, store, rev, coverRev, onOpen = { onOpen(g) }, onHistory = { onHistory(g) }, onUnhide = { onUnhide(g) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultRow(g: Game, store: Store, rev: Int, coverRev: Int, onOpen: () -> Unit, onHistory: () -> Unit, onUnhide: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val art = rememberTileArt(g, coverRev, false)
    val ms = remember(g.id, rev) { store.total(g) }
    val time = if (ms > 0) fmt(ms) else stringResource(R.string.status_not_played)
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).combinedClickable(onClick = onOpen, onLongClick = { menu = true })
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(Radius.sm)).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                val cover = art.cover
                val logo = art.logo
                val icon = art.icon
                when {
                    !art.ready -> Unit
                    cover != null -> Image(remember(cover) { cover.asImageBitmap() }, null, Modifier.size(56.dp), contentScale = ContentScale.Crop)
                    logo != null -> Image(remember(logo) { logo.asImageBitmap() }, null, Modifier.size(56.dp).padding(6.dp), contentScale = ContentScale.Fit)
                    icon != null -> Image(remember(icon) { icon.asImageBitmap() }, null, Modifier.size(56.dp), contentScale = ContentScale.Fit)
                    else -> Text(Initials.of(g.title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(time, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.action_open)) }, onClick = { menu = false; onOpen() })
            DropdownMenuItem(text = { Text(stringResource(R.string.nav_history)) }, onClick = { menu = false; onHistory() })
            DropdownMenuItem(text = { Text(stringResource(R.string.vault_unhide)) }, onClick = { menu = false; onUnhide() })
        }
    }
}
