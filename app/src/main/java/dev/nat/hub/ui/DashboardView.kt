package dev.nat.hub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nat.hub.Game
import dev.nat.hub.R
import dev.nat.hub.Store
import dev.nat.hub.core.GameTimes
import dev.nat.hub.core.HistoryAgg
import dev.nat.hub.core.MonthNav
import dev.nat.hub.core.MonthRank
import dev.nat.hub.core.Selection
import dev.nat.hub.fmt
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import dev.nat.hub.padKeys

private const val DAY_MS = 86_400_000L

/**
 * Dashboard: kartu podium dengan rentang sendiri (bawaan All Time), Overview dengan bulan/minggu sendiri, lalu koleksi.
 * All Time = total per game; rentang lain dihitung dari riwayat harian.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    entries: Map<String, Long>, ids: Set<String>, games: List<Game>, store: Store, coverRev: Int,
    onOpenHistory: (Game) -> Unit, onFilterHome: (Selection) -> Unit, onOpenAllHistory: () -> Unit = {}, modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val current = remember { YearMonth.now() }
    val first = remember(entries, ids) { HistoryAgg.firstMonth(entries, ids) }
    val locale = LocalConfiguration.current.locales[0]
    val monthFmt = remember(locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale) }
    val dayFmt = remember(locale) { DateTimeFormatter.ofPattern("d MMM yyyy", locale) }

    var kind by rememberSaveable { mutableStateOf(0) }   // 0 semua, 1 tahun, 2 bulan, 3 hari, 4 rentang
    var from by rememberSaveable { mutableStateOf(0L) }
    var to by rememberSaveable { mutableStateOf(0L) }
    var menu by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf(0) }            // dialog pemilih yang terbuka (nilai = kind)
    var info by remember { mutableStateOf(false) }
    var database by rememberSaveable { mutableStateOf(false) }
    fun apply(k: Int, a: LocalDate, b: LocalDate) { kind = k; from = a.toEpochDay(); to = b.toEpochDay(); ask = 0 }

    val totals = remember(entries, ids, games, kind, from, to) {
        val out = HashMap<String, Long>()
        if (kind == 0) {
            for (id in ids) store.total(id).let { if (it > 0) out[id] = it }
        } else {
            for (d in from..to) for ((id, ms) in HistoryAgg.dayByTimeId(entries, LocalDate.ofEpochDay(d), ids)) out[id] = (out[id] ?: 0L) + ms
        }
        out
    }
    val ranked = remember(totals, games) {
        val byId = games.associateBy { it.id }
        MonthRank.top(games.map { GameTimes(it.id, it.timeIds, store.last(it)) }, totals).mapNotNull { r -> byId[r.id]?.let { g -> g to r.totalMs } }
    }
    val a = LocalDate.ofEpochDay(from)
    val rangeText = when (kind) {
        0 -> stringResource(R.string.range_all)
        1 -> a.year.toString()
        2 -> YearMonth.from(a).format(monthFmt)
        3 -> a.format(dayFmt)
        else -> a.format(dayFmt) + " – " + LocalDate.ofEpochDay(to).format(dayFmt)
    }

    var weekKey by rememberSaveable { mutableStateOf(MonthNav.key(current)) }
    val month = MonthNav.clamp(MonthNav.fromKey(weekKey), first, current)
    var pickMonth by remember { mutableStateOf(0) }      // 1 = untuk podium, 2 = untuk Overview

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.lg, vertical = Space.md)) {
        Row(Modifier.fillMaxWidth().padding(bottom = Space.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.nav_dashboard), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            IconButton(onClick = { info = true }) { Icon(Icons.Outlined.Info, stringResource(R.string.dash_info_title)) }
            Box {
                AssistChip(onClick = { menu = true }, label = { Text(rangeText) }, trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, null) })
                DropdownMenu(menu, onDismissRequest = { menu = false }, modifier = Modifier.padKeys()) {
                    listOf(R.string.range_all, R.string.range_year, R.string.range_month, R.string.range_day, R.string.range_custom).forEachIndexed { i, label ->
                        DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = {
                            menu = false
                            when (i) { 0 -> kind = 0; 2 -> pickMonth = 1; else -> ask = i }
                        })
                    }
                }
            }
        }
        TotalPodiumCard(fmt(totals.values.sum()), ranked, store, coverRev, onOpenHistory, onAllHistory = { database = true })
        Spacer(Modifier.height(Space.lg))
        WeeklyOverviewCard(entries, ids, month, games, store, coverRev, onCalendar = { pickMonth = 2 })
        Spacer(Modifier.height(Space.lg))
        Text(stringResource(R.string.dashboard_library_label), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(Space.sm))
        IndexProgressionRow(games, store, onFilterHome)
        Spacer(Modifier.height(96.dp))   // supaya bar bawah tidak menutupi baris terakhir
    }

    if (database) DatabasePage(games, store, coverRev, onOpenHistory, onClose = { database = false })
    if (info) {
        AlertDialog(
            modifier = Modifier.padKeys(), onDismissRequest = { info = false },
            title = { Text(stringResource(R.string.dash_info_title)) },
            text = { Text(stringResource(R.string.dash_info_body, first?.format(monthFmt) ?: "-")) },
            confirmButton = { TextButton(onClick = { info = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
    if (pickMonth != 0 || ask == 1) {
        val months = remember(first, current) { MonthNav.options(first, current) }
        val years = ask == 1
        val options = if (years) months.map { it.year }.distinct().map { YearMonth.of(it, 1) } else months
        AlertDialog(
            modifier = Modifier.padKeys(), onDismissRequest = { pickMonth = 0; ask = 0 },
            title = { Text(stringResource(if (years) R.string.range_year else R.string.dashboard_pick_month)) },
            text = {
                LazyColumn {
                    items(options) { m ->
                        Text(
                            if (years) m.year.toString() else m.format(monthFmt),
                            Modifier.fillMaxWidth().clickable {
                                when {
                                    years -> apply(1, m.atDay(1), LocalDate.of(m.year, 12, 31))
                                    pickMonth == 1 -> apply(2, m.atDay(1), m.atEndOfMonth())
                                    else -> weekKey = MonthNav.key(m)
                                }
                                pickMonth = 0
                            }.padding(vertical = Space.md),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickMonth = 0; ask = 0 }) { Text(stringResource(R.string.action_close)) } },
        )
    }
    if (ask == 3) {
        val state = rememberDatePickerState()
        DatePickerDialog(onDismissRequest = { ask = 0 }, confirmButton = {
            TextButton(enabled = state.selectedDateMillis != null, onClick = {
                state.selectedDateMillis?.let { val d = LocalDate.ofEpochDay(it / DAY_MS); apply(3, d, d) }
            }) { Text(stringResource(R.string.action_done)) }
        }) { DatePicker(state) }
    }
    if (ask == 4) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(onDismissRequest = { ask = 0 }, confirmButton = {
            TextButton(enabled = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null, onClick = {
                val s = state.selectedStartDateMillis
                val e = state.selectedEndDateMillis
                if (s != null && e != null) apply(4, LocalDate.ofEpochDay(s / DAY_MS), LocalDate.ofEpochDay(e / DAY_MS))
            }) { Text(stringResource(R.string.action_done)) }
        }) { DateRangePicker(state, Modifier.height(480.dp)) }
    }
}
