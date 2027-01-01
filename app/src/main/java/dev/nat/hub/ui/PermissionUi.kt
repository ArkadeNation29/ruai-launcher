package dev.nat.hub.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nat.hub.R
import dev.nat.hub.Usage
import dev.nat.hub.padKeys

private fun openStorage(ctx: Context) {
    runCatching {
        ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}")))
    }.onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } }
}

/** Coba langsung ke baris app ini (dan sorot); tidak dijamin di semua merek HP, jadi ada jalur cadangan polos. */
private fun openUsage(ctx: Context) {
    val key = ":settings:fragment_args_key"
    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
        .putExtra(key, ctx.packageName)
        .putExtra(":settings:show_fragment_args", Bundle().apply { putString(key, ctx.packageName) })
    runCatching { ctx.startActivity(intent) }
        .onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }
}

/**
 * Popup "Important access" + alur berurutan. Harus selalu ada di komposisi (dialognya sendiri diatur [open]),
 * karena langkah kedua dijalankan saat pengguna kembali dari Settings ([tick] berubah).
 */
@Composable
fun PermissionGate(tick: Int, open: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    // 1 = menunggu hasil izin penyimpanan, lalu lanjut ke akses penggunaan
    var waiting by rememberSaveable { mutableStateOf(0) }
    var sentAt by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(tick) {
        if (waiting == 1 && tick != sentAt) {
            waiting = 0
            // batal (Back tanpa memberi izin): jangan dipaksa ke layar berikutnya
            if (Environment.isExternalStorageManager() && !Usage.granted(ctx)) openUsage(ctx)
        }
    }
    if (!open) return
    val storageOk = remember(tick) { Environment.isExternalStorageManager() }
    val usageOk = remember(tick) { Usage.granted(ctx) }
    var wantStorage by remember { mutableStateOf(true) }
    var wantUsage by remember { mutableStateOf(true) }
    AlertDialog(
        modifier = Modifier.padKeys(),
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.perm_title)) },
        text = {
            Column {
                PermRow(stringResource(R.string.perm_storage), storageOk, wantStorage) { wantStorage = it }
                PermRow(stringResource(R.string.perm_usage), usageOk, wantUsage) { wantUsage = it }
            }
        },
        confirmButton = {
            val storage = !storageOk && wantStorage
            val usage = !usageOk && wantUsage
            TextButton(enabled = storage || usage, onClick = {
                onClose()
                if (storage) {
                    if (usage) { waiting = 1; sentAt = tick }
                    openStorage(ctx)
                } else openUsage(ctx)
            }) { Text(stringResource(R.string.perm_proceed)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.perm_later)) } },
    )
}

@Composable
private fun PermRow(text: String, granted: Boolean, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = granted || checked, enabled = !granted, onValueChange = onChange).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = granted || checked, onCheckedChange = null, enabled = !granted)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
