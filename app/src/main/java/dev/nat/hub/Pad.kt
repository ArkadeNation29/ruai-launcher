package dev.nat.hub

import android.os.SystemClock
import androidx.compose.ui.res.stringResource
import android.view.KeyEvent as AKeyEvent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Kelas ukuran jendela (ambang Material 3: 600dp dan 840dp). Ikut berubah saat jendela DeX diubah ukurannya. */
enum class WindowClass { COMPACT, MEDIUM, EXPANDED }

@Composable
fun windowClass(): WindowClass {
    val w = LocalConfiguration.current.screenWidthDp
    return when {
        w >= 840 -> WindowClass.EXPANDED
        w >= 600 -> WindowClass.MEDIUM
        else -> WindowClass.COMPACT
    }
}

/**
 * Tombol A gamepad = konfirmasi (DPAD_CENTER), B = kembali. Dialog dan menu punya jendela sendiri,
 * jadi pemetaan di Activity tidak sampai ke sana; modifier ini dipasang di tiap dialog/menu.
 */
@Composable
fun Modifier.padKeys(): Modifier {
    val view = LocalView.current
    return this.onPreviewKeyEvent { e ->
        val target = when (e.key) {
            Key.ButtonA -> AKeyEvent.KEYCODE_DPAD_CENTER
            Key.ButtonB -> AKeyEvent.KEYCODE_BACK
            else -> return@onPreviewKeyEvent false
        }
        val action = if (e.type == KeyEventType.KeyDown) AKeyEvent.ACTION_DOWN else AKeyEvent.ACTION_UP
        val t = SystemClock.uptimeMillis()
        // lewat rootView supaya sampai ke jendela dialog/popup (yang menangani BACK), bukan hanya ke konten
        view.rootView.dispatchKeyEvent(AKeyEvent(t, t, action, target, 0))
        true
    }
}

/** Petunjuk tombol, tampil selama input terakhir berasal dari gamepad/keyboard. */
@Composable
fun PadHints() {
    val cs = MaterialTheme.colorScheme
    val hints = listOf(
        "A" to stringResource(R.string.action_open), "X" to stringResource(R.string.hint_menu), "Y" to stringResource(R.string.action_search), "LB/RB" to stringResource(R.string.hint_filter),
        "Start" to stringResource(R.string.nav_view), "Select" to stringResource(R.string.nav_manage), "B" to stringResource(R.string.hint_back),
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        hints.forEach { (k, v) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer) {
                    Text(k, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(v, fontSize = 12.sp, color = cs.onSurfaceVariant)
            }
        }
    }
}
