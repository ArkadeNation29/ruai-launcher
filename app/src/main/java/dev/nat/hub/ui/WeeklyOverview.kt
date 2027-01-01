package dev.nat.hub.ui

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nat.hub.Game
import dev.nat.hub.R
import dev.nat.hub.Store
import dev.nat.hub.core.Bar
import dev.nat.hub.core.BarKind
import dev.nat.hub.core.DayList
import dev.nat.hub.core.GameTimes
import dev.nat.hub.core.HistoryAgg
import dev.nat.hub.core.Initials
import dev.nat.hub.core.MonthNav
import dev.nat.hub.core.ShapeId
import dev.nat.hub.core.WeekBars
import dev.nat.hub.core.WeekLogic
import dev.nat.hub.fmt
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private val CHART_HEIGHT = 150.dp   // tinggi area batang (setel di sini)
private const val RANGE_PATTERN = "d MMM"
private const val DAY_PATTERN = "EEE, d MMM"

/**
 * F2.4 — Weekly Overview (D5): 7 batang Senin–Minggu, panah ganti minggu dalam bulan terpilih, ketuk batang = daftar game hari itu.
 * Hari di luar bulan diredupkan dan tidak dihitung; hari ini punya lencana jam pasir.
 */
@Composable
fun WeeklyOverviewCard(
    entries: Map<String, Long>, ids: Set<String>, month: YearMonth, games: List<Game>, store: Store, coverRev: Int,
    modifier: Modifier = Modifier,
    onCalendar: () -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val today = remember { LocalDate.now() }
    val weeks = remember(month) { WeekLogic.weeksOfMonth(month) }
    val monthKey = MonthNav.key(month)
    var weekIdx by rememberSaveable(monthKey) { mutableStateOf(WeekLogic.defaultWeekIndex(month, today)) }
    val idx = weekIdx.coerceIn(0, weeks.lastIndex)
    val week = weeks[idx]
    var selected by rememberSaveable(monthKey, idx) { mutableStateOf<Long?>(null) }
    val daily = remember(entries, ids, week) { HistoryAgg.dailyTotals(entries, week.days.first().date, week.days.last().date, ids) }
    val bars = remember(week, daily, today) { WeekBars.of(week, daily, today) }
    val locale = LocalConfiguration.current.locales[0]
    val rangeFmt = remember(locale) { DateTimeFormatter.ofPattern(RANGE_PATTERN, locale) }
    val rangeText = week.days.first().date.format(rangeFmt) + " – " + week.days.last().date.format(rangeFmt)

    Surface(shape = RoundedCornerShape(Radius.xl), color = cs.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.xl)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.dashboard_weekly_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(rangeText + " · " + fmt(daily.values.sum()), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                IconButton(onClick = onCalendar) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = stringResource(R.string.dashboard_pick_month))
                }
                Surface(shape = CircleShape, color = cs.surfaceContainerHigh) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { weekIdx = idx - 1 }, enabled = idx > 0) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = stringResource(R.string.dashboard_prev_week))
                        }
                        IconButton(onClick = { weekIdx = idx + 1 }, enabled = idx < weeks.lastIndex) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = stringResource(R.string.dashboard_next_week))
                        }
                    }
                }
            }
            Spacer(Modifier.height(Space.lg))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val barW = maxWidth / 7 - 8.dp
                Row(Modifier.fillMaxWidth()) {
                    bars.forEach { bar ->
                        val epoch = bar.date.toEpochDay()
                        Column(
                            Modifier.weight(1f).clickable(enabled = bar.selectable) { selected = if (selected == epoch) null else epoch },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.height(CHART_HEIGHT).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                                DayBar(bar, barW, isSelected = selected == epoch)
                            }
                            Spacer(Modifier.height(Space.xs))
                            val label = bar.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                            Text(
                                label, style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected == epoch) FontWeight.Bold else FontWeight.Normal,
                                color = if (bar.kind == BarKind.OUTSIDE) cs.onSurfaceVariant.copy(alpha = 0.4f) else cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            val sel = selected
            if (sel != null) {
                Spacer(Modifier.height(Space.lg))
                DayDetail(LocalDate.ofEpochDay(sel), entries, ids, games, store, coverRev, locale)
            }
        }
    }
}

@Composable
private fun DayBar(bar: Bar, barW: Dp, isSelected: Boolean) {
    val cs = MaterialTheme.colorScheme
    val pill = RoundedCornerShape(50)
    val height: Dp
    val color = when (bar.kind) {
        BarKind.ACTIVE -> cs.primary
        else -> cs.surfaceContainerHighest
    }
    height = when (bar.kind) {
        BarKind.ACTIVE -> maxOf(barW, CHART_HEIGHT * bar.fraction)
        BarKind.EMPTY -> barW
        else -> barW * 0.4f
    }
    val alpha = if (bar.kind == BarKind.OUTSIDE) 0.4f else 1f
    val selectedBorder = if (isSelected) Modifier.border(2.dp, cs.onSurface, pill) else Modifier
    Box(Modifier.width(barW).height(height).alpha(alpha)) {
        Box(Modifier.fillMaxSize().clip(pill).background(color).then(selectedBorder))
        if (bar.isToday) {
            Hourglass(
                Modifier.align(if (bar.kind == BarKind.ACTIVE) Alignment.TopCenter else Alignment.Center)
                    .padding(top = if (bar.kind == BarKind.ACTIVE) 4.dp else 0.dp),
                size = barW * 0.75f,
            )
        }
    }
}

/**
 * D5 — jam pasir = periode berjalan. Lencana bergelombang berputar searah jarum jam, ikon berputar berlawanan;
 * diam bila "hapus animasi" aktif. Berjalan hanya selama kartu ada di komposisi (halaman Dashboard terlihat).
 */
@Composable
private fun Hourglass(modifier: Modifier, size: Dp) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val animate = remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
    val spin = if (animate) {
        rememberInfiniteTransition(label = "hourglass").animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Restart), label = "spin",
        )
    } else null
    Box(
        modifier.size(size).graphicsLayer { rotationZ = spin?.value ?: 0f }
            .clip(GameShape(ShapeId.COOKIE9)).background(cs.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.HourglassEmpty, contentDescription = null, tint = cs.onPrimaryContainer,
            modifier = Modifier.size(size * 0.55f).graphicsLayer { rotationZ = -2f * (spin?.value ?: 0f) },
        )
    }
}

@Composable
private fun DayDetail(
    day: LocalDate, entries: Map<String, Long>, ids: Set<String>, games: List<Game>, store: Store, coverRev: Int,
    locale: java.util.Locale,
) {
    val cs = MaterialTheme.colorScheme
    val perId = remember(entries, ids, day) { HistoryAgg.dayByTimeId(entries, day, ids) }
    val list = remember(perId, games) { DayList.of(games.map { GameTimes(it.id, it.timeIds, 0L) }, perId) }
    val byId = remember(games) { games.associateBy { it.id } }
    val dayFmt = remember(locale) { DateTimeFormatter.ofPattern(DAY_PATTERN, locale) }
    val dayLabel = day.format(dayFmt)
    Surface(shape = RoundedCornerShape(Radius.lg), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text(dayLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (list.isEmpty()) {
                Text(stringResource(R.string.dashboard_day_empty), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            } else {
                list.forEach { (id, ms) -> byId[id]?.let { DayGameRow(it, ms, store, coverRev) } }
            }
        }
    }
}

@Composable
private fun DayGameRow(game: Game, ms: Long, store: Store, coverRev: Int) {
    val cs = MaterialTheme.colorScheme
    val art = rememberTileArt(game, coverRev, false)
    val timeText = fmt(ms)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(cs.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            val image = art.icon ?: art.cover ?: art.logo
            if (image != null) {
                Image(image.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Text(Initials.of(game.title), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(Space.md))
        Text(game.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        Text(timeText, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
    }
}
