package dev.nat.hub.ui

import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nat.hub.Game
import dev.nat.hub.R
import dev.nat.hub.Store
import dev.nat.hub.Variant
import kotlinx.coroutines.delay

/** Gaya bar bawah: false = mengambang, true = menempel. */
object BarPrefs {
    var docked by mutableStateOf(false)
    internal var announced: String? = null   // gelembung "Play Again" sekali per sesi / saat game berganti
}

/** Game terakhir yang diluncurkan dari Ruai, tanpa reset harian. */
fun lastPlayed(games: List<Game>, store: Store): Pair<Game, Variant?>? {
    var best: Pair<Game, String>? = null
    var end = 0L
    for (g in games) {
        if (!store.isVisible(g) || store.isConcealed(g)) continue
        for (t in g.timeIds) {
            val e = store.hubSessionEnd(t)
            if (e > end) { end = e; best = g to t }
        }
    }
    val (g, id) = best ?: return null
    return g to g.variants.firstOrNull { it.id == id }
}

/** Sembunyikan bar saat menggulir turun, munculkan saat naik atau mentok bawah. */
class HideOnScroll : NestedScrollConnection {
    var visible by mutableStateOf(true)
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed.y < -2f) visible = false
        if (consumed.y > 2f || available.y < -1f) visible = true
        return Offset.Zero
    }
}

/** Squircle yang bergantian: ikon game terakhir dan segitiga putar, berwarna palet game. */
@Composable
fun PlaySquircle(game: Game, store: Store, coverRev: Int, size: Dp, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val roles = rememberGameRoles(game, store, coverRev)
    val art = rememberTileArt(game, coverRev, false)
    var arrow by remember(game.id) { mutableStateOf(false) }
    LaunchedEffect(game.id) {
        if (Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) return@LaunchedEffect
        while (true) { delay(if (arrow) 1700 else 4500); arrow = !arrow }
    }
    val pic = art.icon ?: art.cover ?: art.logo
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(roles?.container ?: cs.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(arrow || pic == null, label = "play") { showArrow ->
            if (showArrow || pic == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.PlayArrow, stringResource(R.string.bar_play), tint = roles?.onContainer ?: cs.onSecondaryContainer)
                }
            } else {
                Image(remember(pic) { pic.asImageBitmap() }, stringResource(R.string.bar_play), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
fun BottomBar(
    page: Int, onSelect: (Int) -> Unit, last: Game?, store: Store, coverRev: Int, onPlay: () -> Unit,
    visible: Boolean, modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val docked = BarPrefs.docked
    var bubble by remember { mutableStateOf(false) }
    var grow by remember { mutableStateOf(0) }   // lebar teks gelembung saat ini (px)
    LaunchedEffect(last?.id) {
        val id = last?.id ?: return@LaunchedEffect
        if (BarPrefs.announced == id) return@LaunchedEffect
        BarPrefs.announced = id
        bubble = true
        delay(2000)
        bubble = false
    }
    val play: @Composable (Modifier) -> Unit = { m ->
        if (last != null) {
            Row(
                m.heightIn(min = 48.dp).clip(CircleShape).clickable(onClick = onPlay).padding(horizontal = Space.sm),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                PlaySquircle(last, store, coverRev, 36.dp)
                Box(Modifier.onSizeChanged { grow = it.width }) {
                    androidx.compose.animation.AnimatedVisibility(
                        bubble, enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
                        exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(),
                    ) {
                        Text(
                            stringResource(R.string.bar_play_two), Modifier.padding(start = Space.xs), maxLines = 2, softWrap = false,
                            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 12.sp),
                        )
                    }
                }
            }
        }
    }
    AnimatedVisibility(docked || visible, modifier, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
        if (docked) {
            Surface(Modifier.fillMaxWidth(), color = cs.surfaceContainer) {
                Row(Modifier.navigationBarsPadding().padding(horizontal = Space.sm, vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                    val tint: @Composable (Boolean) -> Color = { if (it) cs.onPrimaryContainer else cs.onSurfaceVariant }
                    DockTab(stringResource(R.string.nav_home), page == 0, Modifier.weight(1f), { onSelect(0) }) {
                        Icon(Icons.Outlined.Home, null, Modifier.size(28.dp), tint = tint(page == 0))
                    }
                    DockTab(stringResource(R.string.nav_dashboard), page == 1, Modifier.weight(1f), { onSelect(1) }) {
                        Icon(Icons.Outlined.Dashboard, null, Modifier.size(28.dp), tint = tint(page == 1))
                    }
                    if (last != null) {
                        DockTab(stringResource(R.string.bar_play), false, Modifier.weight(1f), onPlay) {
                            PlaySquircle(last, store, coverRev, 34.dp)
                        }
                    }
                }
            }
        } else {
            Surface(
                // pil di tengah melebar ke dua sisi; geser setengahnya supaya tepi kiri tidak bergerak
                Modifier.offset { IntOffset(grow / 2, 0) }.navigationBarsPadding().padding(bottom = Space.md), shape = CircleShape,
                color = cs.surfaceContainerHigh, tonalElevation = 3.dp, shadowElevation = 6.dp,
            ) {
                Row(Modifier.padding(Space.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Tab(Icons.Outlined.Home, stringResource(R.string.nav_home), page == 0, page == 0) { onSelect(0) }
                    Tab(Icons.Outlined.Dashboard, stringResource(R.string.nav_dashboard), page == 1, page == 1) { onSelect(1) }
                    play(Modifier)
                }
            }
        }
    }
}

/** Tab bar menempel: ikon di atas (berlatar saat aktif), teks di bawah, rata tengah. */
@Composable
private fun DockTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(width = 64.dp, height = 36.dp).clip(CircleShape).background(if (selected) cs.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) cs.onSurface else cs.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun Tab(icon: ImageVector, label: String, selected: Boolean, showLabel: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tint = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant
    Row(
        modifier.heightIn(min = 48.dp).clip(CircleShape).background(if (selected) cs.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = Space.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, label, tint = tint)
        if (showLabel) Text(label, Modifier.padding(start = Space.xs), style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1, softWrap = false)
    }
}

/** Tombol bulat di batas atas daftar: ketuk untuk kembali ke atas. */
@Composable
fun ScrollDrop(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    AnimatedVisibility(visible, modifier, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
        Surface(
            onClick = onClick, color = cs.surfaceContainerHighest, shape = CircleShape, shadowElevation = 6.dp,
            modifier = Modifier.padding(top = Space.xs).size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.scroll_top), tint = cs.primary)
            }
        }
    }
}

/** Scrollbar tipis (penunjuk posisi) yang memudar saat diam. Posisi dihitung dari indeks item. */
@Composable
fun Modifier.gridScrollbar(state: LazyGridState): Modifier {
    val alpha by animateFloatAsState(if (state.isScrollInProgress) 0.7f else 0f, tween(if (state.isScrollInProgress) 100 else 900), label = "bar")
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    return drawWithContent {
        drawContent()
        val info = state.layoutInfo
        val total = info.totalItemsCount
        val shown = info.visibleItemsInfo.size
        if (alpha > 0f && total > shown && shown > 0) {
            val h = (size.height * shown / total).coerceAtLeast(32.dp.toPx())
            val y = (size.height - h) * (state.firstVisibleItemIndex.toFloat() / (total - shown)).coerceIn(0f, 1f)
            val w = 4.dp.toPx()
            drawRoundRect(color.copy(alpha = alpha), Offset(size.width - w, y), Size(w, h), CornerRadius(w / 2))
        }
    }
}
