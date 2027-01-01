package dev.nat.hub.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.nat.hub.R
import dev.nat.hub.core.PadCode
import dev.nat.hub.core.PadCodeEdit
import dev.nat.hub.core.PadKey
import dev.nat.hub.core.PinLogic
import dev.nat.hub.core.PinSetup
import dev.nat.hub.core.VaultConfig
import dev.nat.hub.core.VaultController
import dev.nat.hub.core.VaultDefaults
import kotlinx.coroutines.delay

private val PAD_ROWS = listOf(
    listOf(PadKey.UP, PadKey.DOWN, PadKey.LEFT, PadKey.RIGHT),
    listOf(PadKey.A, PadKey.B, PadKey.X, PadKey.Y),
    listOf(PadKey.LB, PadKey.RB),
)

/**
 * S4c-3 — pengaturan Brankas: PIN (opsional, bawaan mati; kode pemulihan sekali tampil), jumlah ketukan pada judul, dan kode urutan gamepad.
 * Hanya bisa dibuka dari layar Brankas (jadi hanya saat Brankas terbuka); menutup sendiri bila Brankas terkunci. [onChanged] dipanggil setelah
 * setiap perubahan supaya pemanggil menyimpan konfigurasi.
 */
@Composable
fun VaultSettingsDialog(vault: VaultController, onTouch: () -> Unit, onChanged: () -> Unit, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var cfg by remember { mutableStateOf(vault.config) }
    var setPin by remember { mutableStateOf(false) }
    var offPin by remember { mutableStateOf(false) }
    var editPad by remember { mutableStateOf(false) }
    var recovery by remember { mutableStateOf<String?>(null) }
    fun changed() { cfg = vault.config; onChanged() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            if (!vault.isOpen(System.currentTimeMillis())) { onClose(); break }
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = cs.background) {
            Column(
                Modifier.fillMaxSize().systemBarsPadding().pointerInput(Unit) {
                    awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); onTouch() } }
                },
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close)) }
                    Text(
                        stringResource(R.string.vault_settings_title), Modifier.padding(start = 4.dp),
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                    )
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Surface(shape = RoundedCornerShape(Radius.lg), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.vs_pin), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(stringResource(R.string.vs_pin_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                Switch(checked = cfg.pinEnabled, onCheckedChange = { on -> if (on) setPin = true else offPin = true })
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.vs_taps), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(stringResource(R.string.vs_taps_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                IconButton(
                                    enabled = cfg.tapCount > VaultConfig.TAP_MIN,
                                    onClick = { vault.setTapCount(cfg.tapCount - 1); changed() },
                                ) { Icon(Icons.Outlined.Remove, contentDescription = null) }
                                Text(cfg.tapCount.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                IconButton(
                                    enabled = cfg.tapCount < VaultConfig.TAP_MAX,
                                    onClick = { vault.setTapCount(cfg.tapCount + 1); changed() },
                                ) { Icon(Icons.Outlined.Add, contentDescription = null) }
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(stringResource(R.string.vs_pad), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.vs_pad_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        PadCodeEdit.describe(cfg.padCode), Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace,
                                    )
                                    FilledTonalButton(onClick = { editPad = true }) { Text(stringResource(R.string.vs_pad_edit)) }
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = { vault.setTapCount(VaultDefaults.TAP_COUNT); vault.setPadCode(VaultDefaults.PAD_CODE); changed() },
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text(stringResource(R.string.vs_defaults)) }
                }
            }
        }
    }

    if (setPin) SetPinDialog(
        onSet = { pin -> recovery = vault.enablePin(pin); changed(); setPin = false },
        onCancel = { setPin = false },
    )
    if (offPin) AlertDialog(
        onDismissRequest = { offPin = false },
        title = { Text(stringResource(R.string.vs_pin_off_title)) },
        text = { Text(stringResource(R.string.vs_pin_off_body)) },
        confirmButton = { TextButton(onClick = { vault.disablePin(); changed(); offPin = false }) { Text(stringResource(R.string.vs_turn_off)) } },
        dismissButton = { TextButton(onClick = { offPin = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
    recovery?.let { code ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.vs_recovery_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.vs_recovery_body), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Text(code, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = { TextButton(onClick = { recovery = null }) { Text(stringResource(R.string.vs_recovery_done)) } },
        )
    }
    if (editPad) PadCodeDialog(
        initial = cfg.padCode,
        onSave = { code -> vault.setPadCode(code); changed(); editPad = false },
        onCancel = { editPad = false },
    )
}

@Composable
private fun SetPinDialog(onSet: (String) -> Unit, onCancel: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val res = PinSetup.check(pin, again)
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.vs_pin_new)) },
        text = {
            Column {
                OutlinedTextField(
                    value = pin, onValueChange = { v -> pin = v.filter { it.isDigit() }.take(PinLogic.PIN_MAX) }, singleLine = true,
                    label = { Text(stringResource(R.string.vs_pin_rule)) }, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = again, onValueChange = { v -> again = v.filter { it.isDigit() }.take(PinLogic.PIN_MAX) }, singleLine = true,
                    label = { Text(stringResource(R.string.vs_pin_repeat)) }, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth(),
                )
                if (again.isNotEmpty() && res == PinSetup.Result.MISMATCH) {
                    Text(stringResource(R.string.vs_pin_mismatch), color = cs.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = { TextButton(enabled = res == PinSetup.Result.OK, onClick = { onSet(pin) }) { Text(stringResource(R.string.vs_pad_save)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun PadCodeDialog(initial: List<PadKey>, onSave: (List<PadKey>) -> Unit, onCancel: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var keys by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.vs_pad_title)) },
        text = {
            Column {
                Text(stringResource(R.string.vs_pad_rule), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Text(
                    PadCodeEdit.describe(keys), Modifier.padding(vertical = 12.dp),
                    style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace,
                )
                for (row in PAD_ROWS) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (k in row) {
                            FilledTonalButton(
                                onClick = { keys = PadCodeEdit.add(keys, k) }, enabled = keys.size < VaultDefaults.CODE_MAX,
                                modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp),
                            ) { Text(PadCodeEdit.label(k), maxLines = 1) }
                        }
                    }
                }
                Row {
                    TextButton(onClick = { keys = PadCodeEdit.undo(keys) }, enabled = keys.isNotEmpty()) { Text(stringResource(R.string.vs_pad_undo)) }
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = { keys = PadCodeEdit.clear() }, enabled = keys.isNotEmpty()) { Text(stringResource(R.string.vs_pad_clear)) }
                }
            }
        },
        confirmButton = { TextButton(enabled = PadCode.isValid(keys), onClick = { onSave(keys) }) { Text(stringResource(R.string.vs_pad_save)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
}
