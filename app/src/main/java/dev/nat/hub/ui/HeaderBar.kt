package dev.nat.hub.ui

import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings as SettingsIcon
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nat.hub.R
import dev.nat.hub.fmt

/** Header satu baris: Ruai, waktu main hari ini, lalu [i] (hanya bila ada izin kurang), cari, setelan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeHeader(
    wide: Boolean,
    todayMs: Long,
    live: Boolean,
    showInfo: Boolean,
    onInfo: () -> Unit,
    onSearch: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    onTitleTap: () -> Unit,
) {
    val narrow = LocalConfiguration.current.screenWidthDp < 340
    val title: @Composable () -> Unit = {
        Text(
            stringResource(R.string.app_name),
            modifier = Modifier.clip(RoundedCornerShape(Radius.xs))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onTitleTap),
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 1,
        )
    }
    val time: @Composable () -> Unit = {
        Row(
            Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(Radius.sm)).clickable(onClick = onHistory).padding(horizontal = Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiveDot(live)
            Spacer(Modifier.width(Space.sm))
            Text(fmt(todayMs), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (narrow) Column(Modifier.weight(1f)) { title(); time() }
        else Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { title(); Spacer(Modifier.width(Space.sm)); time() }
        if (showInfo) {
            IconButton(onClick = onInfo) {
                Box {
                    Icon(Icons.Outlined.Info, stringResource(R.string.perm_title))
                    // titik di sudut kotak ikon (di luar lingkaran "i"), diberi tepi supaya terpisah
                    Box(
                        Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp).size(11.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape).padding(1.5.dp)
                            .background(androidx.compose.ui.res.colorResource(R.color.notice_red), CircleShape),
                    )
                }
            }
        }
        if (!wide) {
            IconButton(onClick = onSearch) { Icon(Icons.Outlined.Search, stringResource(R.string.action_search)) }
            IconButton(onClick = onSettings) { Icon(Icons.Outlined.SettingsIcon, stringResource(R.string.nav_settings)) }
        }
    }
}

/** Titik berdenyut pelan selama akses penggunaan aktif; abu-abu diam bila mati atau animasi dimatikan. */
@Composable
private fun LiveDot(live: Boolean) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val animate = live && remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
    val color = if (live) cs.primary else cs.outline
    if (!animate) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        return
    }
    val pulse = rememberInfiniteTransition(label = "dot").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200), RepeatMode.Restart), label = "pulse",
    )
    Box(
        Modifier.size(8.dp).drawBehind {
            drawCircle(color.copy(alpha = 0.4f * (1f - pulse.value)), radius = size.minDimension / 2 * (1f + pulse.value * 1.2f))
            drawCircle(color)
        },
    )
}
