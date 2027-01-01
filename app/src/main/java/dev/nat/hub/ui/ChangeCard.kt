package dev.nat.hub.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nat.hub.R
import dev.nat.hub.core.ChangeNotice

/**
 * P2.2 — kartu mengambang "folder game berubah": muncul bila pemeriksaan ringan menemukan perubahan (tidak lagi memindai otomatis), tetap sampai ditutup
 * atau dipindai. Aksi: Tinjau (daftar folder), Pindai semua, tutup. Ditempatkan pemanggil (di atas tombol navigasi, tidak menutupi tile).
 */
@Composable
fun ChangeCard(visible: Boolean, count: Int, onReview: () -> Unit, onScan: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = visible, modifier = modifier,
        enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        Surface(shape = RoundedCornerShape(Radius.lg), color = cs.secondaryContainer, tonalElevation = 3.dp, shadowElevation = 8.dp) {
            Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.padding(top = 2.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.change_title, count), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSecondaryContainer)
                    Text(stringResource(R.string.change_body), style = MaterialTheme.typography.bodySmall, color = cs.onSecondaryContainer.copy(alpha = 0.8f))
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onReview) { Text(stringResource(R.string.change_review)) }
                        Button(onClick = onScan) { Text(stringResource(R.string.change_scan)) }
                    }
                }
                IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close), tint = cs.onSecondaryContainer) }
            }
        }
    }
}

/** Daftar folder yang berubah (nama pendek) dengan pilihan memindai. */
@Composable
fun ChangeListDialog(dirs: List<String>, onScan: () -> Unit, onClose: () -> Unit) {
    val s = ChangeNotice.summary(dirs)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.change_list_title)) },
        text = {
            Column {
                for (name in s.names) Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
                if (s.more > 0) Text(stringResource(R.string.change_more, s.more), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(onClick = onScan) { Text(stringResource(R.string.change_scan)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) } },
    )
}
