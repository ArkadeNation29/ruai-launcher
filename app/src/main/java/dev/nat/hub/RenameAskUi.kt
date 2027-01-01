package dev.nat.hub

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nat.hub.core.AskCandidate
import dev.nat.hub.core.RenameAsk
import dev.nat.hub.ui.Radius

/** P3.2 — kartu mengambang di Home: ada game yang mungkin berganti nama. */
@Composable
fun RenameAskCard(ask: RenameAsk, count: Int, onChoose: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(Radius.lg), color = cs.secondaryContainer, tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 8.dp)) {
            Text(stringResource(R.string.ask_title, count), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSecondaryContainer)
            Text(stringResource(R.string.ask_body, ask.title), style = MaterialTheme.typography.bodySmall, color = cs.onSecondaryContainer)
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onLater) { Text(stringResource(R.string.ask_later)) }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onChoose) { Text(stringResource(R.string.ask_choose)) }
            }
        }
    }
}

@Composable
fun RenameAskDialog(ask: RenameAsk, onYes: (AskCandidate) -> Unit, onNo: () -> Unit, onLater: () -> Unit) {
    // tidak ada pilihan bawaan bila kandidat lebih dari satu, supaya data tidak salah pindah
    var picked by remember(ask) { mutableStateOf(ask.candidates.singleOrNull()) }
    AlertDialog(
        modifier = Modifier.padKeys(),
        onDismissRequest = onLater,
        title = { Text(stringResource(R.string.ask_dialog_title, ask.title)) },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                for (c in ask.candidates) {
                    val where = c.id.substringAfterLast(':').substringAfterLast('/')
                    Row(Modifier.fillMaxWidth().clickable { picked = c }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = picked == c, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(c.title, style = MaterialTheme.typography.bodyMedium)
                            Text(where, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TextButton(onClick = onNo) { Text(stringResource(R.string.ask_no)) }
            }
        },
        confirmButton = { TextButton(enabled = picked != null, onClick = { picked?.let(onYes) }) { Text(stringResource(R.string.ask_yes)) } },
        dismissButton = { TextButton(onClick = onLater) { Text(stringResource(R.string.ask_later)) } },
    )
}
