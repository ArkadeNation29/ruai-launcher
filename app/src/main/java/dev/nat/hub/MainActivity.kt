package dev.nat.hub

import android.app.Activity
import dev.nat.hub.ui.UiGate
import dev.nat.hub.ui.gridScrollbar
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import dev.nat.hub.ui.DashboardScreen
import dev.nat.hub.ui.SettingsScreen
import dev.nat.hub.ui.ManagePage
import dev.nat.hub.ui.ManageActions
import dev.nat.hub.core.PageNav
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import dev.nat.hub.ui.GroupHeader
import dev.nat.hub.ui.CollectionBar
import dev.nat.hub.core.StatusLogic
import dev.nat.hub.core.Status
import dev.nat.hub.core.Selection
import dev.nat.hub.core.GroupFilter
import dev.nat.hub.core.GameFacts
import dev.nat.hub.core.FilterNav
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import dev.nat.hub.ui.HomeHeader
import androidx.compose.foundation.lazy.grid.GridItemSpan
import dev.nat.hub.ui.TileDiet
import dev.nat.hub.ui.AppScanner
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import dev.nat.hub.ui.watchedPackages
import dev.nat.hub.ui.rememberTileArt
import dev.nat.hub.ui.launcherPackages
import dev.nat.hub.ui.Perf
import dev.nat.hub.ui.LibraryState
import dev.nat.hub.core.ScanPolicy
import dev.nat.hub.core.DirCheck
import dev.nat.hub.core.StorageAction
import dev.nat.hub.core.StoragePlan
import dev.nat.hub.ui.rememberGameRoles
import dev.nat.hub.ui.Space
import dev.nat.hub.core.Initials
import dev.nat.hub.ui.Radius
import dev.nat.hub.ui.GameRackTypography
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.NotInterested
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Image as ImageIcon
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    // naik tiap kali hub dibuka lagi: pemicu rescan + sync waktu main
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))   // U3: bahasa pilihan di bawah Android 13
    }

    private val tick = mutableIntStateOf(0)
    private val padMode = mutableStateOf(false)   // true selama input terakhir dari gamepad/keyboard (bukan sentuhan)
    private val keys = MutableSharedFlow<String>(extraBufferCapacity = 16)   // pintasan global untuk layar utama
    // S4c-2: pengendali Brankas dipegang Activity supaya tombol gamepad (Start+Select) bisa diproses di dispatchKeyEvent
    private lateinit var vaultPrefs: VaultPrefs
    private lateinit var vault: dev.nat.hub.core.VaultController
    private val vaultKeys by lazy { dev.nat.hub.core.VaultKeyRouter(vault) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TileDiet.mode = intent.getIntExtra("tilemode", 0)   // uji A/B performa; 0 = normal
        requestedOrientation = Store(this).pref("orient", OrientMode.AUTO).flag
        enableEdgeToEdge()
        vaultPrefs = VaultPrefs(this)
        vault = dev.nat.hub.core.VaultController(vaultPrefs.load(), dev.nat.hub.core.VaultSession(), vaultPrefs.loadGate())
        setContent { HubTheme { HubScreen(tick.intValue, keys, padMode.value, vault, vaultPrefs) } }
    }

    override fun onResume() {
        super.onResume()
        tick.intValue++
    }

    override fun onPause() {
        super.onPause()
        vaultKeys.reset()   // UP yang hilang saat jendela kehilangan fokus tidak boleh menelan tombol selamanya
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN && ev.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)) padMode.value = false
        return super.dispatchTouchEvent(ev)
    }

    /**
     * Gamepad dan keyboard di jendela utama (dialog/menu punya jendela sendiri, lihat padKeys):
     * A = konfirmasi, B = kembali, Y atau Ctrl+F = cari, LB/RB atau Q/E = ganti halaman, Ctrl+1/2 = loncat halaman,
     * Start = Tampilan, Select = Kelola. Q/E dan Ctrl+1/2 dilepas saat mengetik di pencarian (UiGate).
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        // S4c-2: Start+Select membuka mode dengar Brankas; urutan kode berikutnya ditelan (lihat VaultKeyRouter)
        val vk = vaultKeys.onKey(code, event.action == KeyEvent.ACTION_DOWN, event.repeatCount, System.currentTimeMillis())
        if (vk.chord) window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        when (vk.entry) {
            dev.nat.hub.core.VaultController.Entry.OPEN -> keys.tryEmit("vault_open")
            dev.nat.hub.core.VaultController.Entry.NEED_PIN -> keys.tryEmit("vault_pin")
            else -> Unit
        }
        if (vk.swallow) return true
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT -> padMode.value = true
        }
        if (code == KeyEvent.KEYCODE_BUTTON_A || code == KeyEvent.KEYCODE_BUTTON_B) {
            val target = if (code == KeyEvent.KEYCODE_BUTTON_A) KeyEvent.KEYCODE_DPAD_CENTER else KeyEvent.KEYCODE_BACK
            return super.dispatchKeyEvent(KeyEvent(event.downTime, event.eventTime, event.action, target, event.repeatCount))
        }
        val cmd = when {
            code == KeyEvent.KEYCODE_BUTTON_Y -> "search"
            code == KeyEvent.KEYCODE_F && event.isCtrlPressed -> "search"
            code == KeyEvent.KEYCODE_BUTTON_L1 -> "prev"
            code == KeyEvent.KEYCODE_BUTTON_R1 -> "next"
            code == KeyEvent.KEYCODE_Q && !UiGate.typing && !event.isCtrlPressed -> "prev"
            code == KeyEvent.KEYCODE_E && !UiGate.typing && !event.isCtrlPressed -> "next"
            code == KeyEvent.KEYCODE_1 && event.isCtrlPressed && !UiGate.typing -> "page1"
            code == KeyEvent.KEYCODE_2 && event.isCtrlPressed && !UiGate.typing -> "page2"
            code == KeyEvent.KEYCODE_BUTTON_START -> "view"
            code == KeyEvent.KEYCODE_BUTTON_SELECT -> "manage"
            code == KeyEvent.KEYCODE_ESCAPE -> "escape"
            else -> null
        }
        if (cmd != null) {
            if (event.action == KeyEvent.ACTION_UP) keys.tryEmit(cmd)
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun toast(ctx: Context, @StringRes id: Int, vararg args: Any) =
    Toast.makeText(ctx, ctx.getString(id, *args), Toast.LENGTH_SHORT).show()

// ---------- tema: warna dinamis (Material You) + bentuk besar ala Expressive ----------

private val FallbackDark = darkColorScheme(
    primary = Color(0xFF9BD1E8), onPrimary = Color(0xFF003546),
    primaryContainer = Color(0xFF1F4D61), onPrimaryContainer = Color(0xFFC0E8FF),
    secondary = Color(0xFFB4C9D6), onSecondary = Color(0xFF1F333D),
    secondaryContainer = Color(0xFF354A55), onSecondaryContainer = Color(0xFFD0E5F3),
    tertiary = Color(0xFFC7C2EA), onTertiary = Color(0xFF2F2D50),
    tertiaryContainer = Color(0xFF47446A), onTertiaryContainer = Color(0xFFE3DFFF),
    background = Color(0xFF0F1417), onBackground = Color(0xFFDEE3E7),
    surface = Color(0xFF0F1417), onSurface = Color(0xFFDEE3E7), onSurfaceVariant = Color(0xFFC0C7CD),
    surfaceContainer = Color(0xFF1B2023), surfaceContainerHigh = Color(0xFF252B2E),
    surfaceContainerHighest = Color(0xFF303639),
)

private val FallbackLight = lightColorScheme(
    primary = Color(0xFF2B6580), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC0E8FF), onPrimaryContainer = Color(0xFF001F2C),
    secondary = Color(0xFF4D616D), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD0E5F3), onSecondaryContainer = Color(0xFF081E28),
    tertiary = Color(0xFF5E5B83), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE3DFFF), onTertiaryContainer = Color(0xFF1A1839),
    background = Color(0xFFF6FAFE), onBackground = Color(0xFF171C1F),
    surface = Color(0xFFF6FAFE), onSurface = Color(0xFF171C1F), onSurfaceVariant = Color(0xFF40484D),
    surfaceContainer = Color(0xFFEAEEF2), surfaceContainerHigh = Color(0xFFE4E9EC),
    surfaceContainerHighest = Color(0xFFDEE3E7),
)

private val HubShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.xs),
    small = RoundedCornerShape(Radius.sm),
    medium = RoundedCornerShape(Radius.md),
    large = RoundedCornerShape(Radius.lg),
    extraLarge = RoundedCornerShape(Radius.xl),
)

private val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun HubTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> FallbackDark
        else -> FallbackLight
    }
    MaterialTheme(colorScheme = scheme, shapes = HubShapes, typography = GameRackTypography) {
        Surface(Modifier.fillMaxSize(), color = scheme.background, contentColor = scheme.onBackground, content = content)
    }
}

// ---------- layar utama ----------

@Composable
private fun HubScreen(tick: Int, keys: SharedFlow<String>, padMode: Boolean, vault: dev.nat.hub.core.VaultController, vaultPrefs: VaultPrefs) {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    val scope = rememberCoroutineScope()

    var all by remember { mutableStateOf(LibraryState.combined()) }
    var rev by remember { mutableIntStateOf(0) }        // naik tiap data berubah (total, visibilitas, nama)
    var coverRev by remember { mutableIntStateOf(0) }   // naik tiap cover berubah
    var storageOk by remember { mutableStateOf(true) }
    var usageOk by remember { mutableStateOf(true) }
    var selection by remember { mutableStateOf(Selection()) }   // filter My Collection (H3), multi-pilih
    var tagFor by remember { mutableStateOf<Game?>(null) }
    var coverFor by remember { mutableStateOf<Game?>(null) }
    var sort by remember { mutableStateOf(store.pref("sort", SortMode.RECENT)) }
    var layout by remember { mutableStateOf(store.pref("layout", LayoutMode.ICON)) }
    var orient by remember { mutableStateOf(store.pref("orient", OrientMode.AUTO)) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }   // F4: halaman Pengaturan
    var settingsStart by remember { mutableStateOf("root") }   // halaman awal Pengaturan ("detect" dari banner game hilang)
    var showView by remember { mutableStateOf(false) }
    var variantFor by remember { mutableStateOf<Game?>(null) }
    var pickFor by remember { mutableStateOf<Game?>(null) }
    var renameFor by remember { mutableStateOf<Game?>(null) }
    var history by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var resetFor by remember { mutableStateOf<Pair<String, List<String>?>?>(null) }   // ids null = semua game
    var ignoreFor by remember { mutableStateOf<Game?>(null) }   // S5: game yang menunggu konfirmasi Abaikan
    var hideFor by remember { mutableStateOf<Game?>(null) }   // S2: game yang menunggu konfirmasi Hide

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = pickFor
        if (uri != null && target != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { Covers.save(ctx, target.id, uri) }
                if (ok) coverRev++ else toast(ctx, R.string.toast_image_unreadable)
            }
        }
    }

    BackHandler(enabled = searching) { searching = false; query = "" }

    LaunchedEffect(orient) { ctx.findActivity()?.requestedOrientation = orient.flag }

    var scanning by remember { mutableStateOf(false) }
    var firstRun by remember { mutableStateOf(false) }   // P2: belum ada indeks, pemakai baru: tanpa auto-detect
    var changeDirs by remember { mutableStateOf<List<String>>(emptyList()) }   // P2.2: folder yang terdeteksi berubah dan belum dipindai
    var changeDismissed by remember { mutableStateOf<String?>(null) }
    var showChangeList by remember { mutableStateOf(false) }
    var askLater by remember { mutableStateOf<Set<String>>(emptySet()) }   // P3.2: "Nanti" berlaku sampai app dibuka ulang
    var askOpen by remember { mutableStateOf(false) }
    var scanReq by remember { mutableIntStateOf(0) }        // naik = "Detect games" manual (pindai penuh)
    var scanHandled by remember { mutableIntStateOf(0) }
    val syncMutex = remember { Mutex() }

    // Pelacak waktu: jalan segera, terpisah dari pemindaian, dan tidak ikut terbatalkan saat hub dibuka berulang kali.
    fun requestSync() {
        scope.launch(Dispatchers.IO) {
            syncMutex.withLock {
                Perf.time("usageSync") { Usage.sync(ctx, store, watchedPackages(store, LibraryState.apps)) }
            }
            withContext(Dispatchers.Main) { rev++ }
        }
    }

    LaunchedEffect(tick, scanReq) {
        storageOk = Environment.isExternalStorageManager()
        usageOk = Usage.granted(ctx)
        val force = scanReq != scanHandled
        scanHandled = scanReq
        requestSync()
        // event UsageStats kadang terlambat: cek ulang singkat selama masih ada sesi terbuka / baru meluncurkan game
        launch {
            for (d in ScanPolicy.TRACKER_DELAYS_MS) {
                delay(d)
                val open = store.loadMap("open").size
                if (!ScanPolicy.shouldRecheckTracker(open, store.p.getLong("lastLaunchAt", 0L), System.currentTimeMillis())) break
                requestSync()
            }
        }
        // penyimpanan (J2ME + ROM) dipindai jarang; app dipindai ulang hanya bila himpunan paket launcher berubah
        var firstRunNow = false
        // bar progres hanya muncul bila pemindaian lebih lama dari 0,4 dtk (dengan cache, cold start nyaris tak terlihat)
        val progressJob = launch { delay(400); scanning = true }
        val games = withContext(Dispatchers.IO) {
            var changed = false
            if (storageOk && LibraryState.storage == null) {            // P2: muat indeks tersimpan (tanpa memindai)
                val tLoad = System.nanoTime()
                Perf.time("indexLoad") { IndexStore.load(ctx) }?.let { idx ->
                    LibraryState.storage = IndexStore.toGames(idx)
                    LibraryState.infoLoadMs = (System.nanoTime() - tLoad) / 1_000_000
                    LibraryState.infoKind = 1
                    LibraryState.dirs = idx.dirs
                    LibraryState.hasIndex = true
                    changed = true
                }
            }
            val now0 = System.currentTimeMillis()
            val action = StoragePlan.action(
                storageOk, LibraryState.hasIndex, store.p.getStringSet("known", emptySet()).isNullOrEmpty(), LibraryState.storageAt, now0, force,
            )
            var scanStorage = action == StorageAction.SCAN
            if (action == StorageAction.VERIFY) {                        // L0/L1: bandingkan cap waktu folder, tanpa membuka isinya
                val tVerify = System.nanoTime()
                val diff = Perf.time("verifyDirs") { DirCheck.changed(LibraryState.dirs, IndexStore::stat) }
                LibraryState.infoVerifyMs = (System.nanoTime() - tVerify) / 1_000_000
                LibraryState.storageAt = now0
                // P2.2: perubahan tidak memicu pindai otomatis; kartu perubahan menawarkan keputusan
                if (diff.isNotEmpty()) changeDirs = diff
            }
            firstRunNow = action == StorageAction.FIRST_RUN
            if (scanStorage) {
                changeDirs = emptyList()   // P2.2: pindai penuh menyelesaikan perubahan yang tertunda
                val tScan = System.nanoTime()
                val before = LibraryState.storage ?: emptyList()
                val scanned = Perf.time("fingerprints") {
                    Fingerprints.fill(Perf.time("scanJ2me") { scanJ2me() } + Perf.time("scanEmu") { scanEmu() }, before)
                }
                Perf.time("renames") { Renames.apply(store, ctx, before, scanned) }   // P3: data ikut pindah SEBELUM registerNew/trackMissing
                LibraryState.storage = scanned
                LibraryState.storageAt = System.currentTimeMillis()
                LibraryState.dirs = Perf.time("snapshotDirs") { IndexStore.snapshotDirs() }
                IndexStore.save(ctx, IndexStore.fromGames(LibraryState.storage ?: emptyList(), LibraryState.storageAt ?: now0, LibraryState.dirs, ctx))
                LibraryState.hasIndex = true
                LibraryState.infoScanMs = (System.nanoTime() - tScan) / 1_000_000
                LibraryState.infoKind = 2
                changed = true
            } else if (!storageOk && LibraryState.storage?.isNotEmpty() == true) {
                LibraryState.storage = emptyList()
                changed = true
            }
            val names = Perf.time("launcherPackages") { launcherPackages(ctx, force) }
            if (!firstRunNow && (force || LibraryState.apps == null || names != LibraryState.appNames)) {
                LibraryState.apps = Perf.time("scanApps") { AppScanner.scan(ctx) }
                LibraryState.appNames = names
                changed = true
            }
            val combined = LibraryState.combined()
            if (changed) {
                store.registerNew(combined)
                store.trackMissing(combined, missingHealth(storageOk, LibraryState.apps != null, combined), System.currentTimeMillis())
                    .purged.forEach { Covers.file(ctx, it).delete() }   // S3
                store.p.edit().putStringSet(
                    "watchedPk", combined.filter { it.kind == Kind.APP && store.isTracked(it) }.map { it.ref }.toSet(),
                ).apply()
            }
            combined
        }
        progressJob.cancel()
        scanning = false
        firstRun = firstRunNow
        if (games != all) all = games
        requestSync()   // daftar app yang dipantau mungkin berubah
        rev++
    }

    // nama kustom diterapkan di sini, jadi urutan, pencarian, dan dialog semuanya ikut
    // nama kustom, platform, dan tag diterapkan di sini, jadi urutan, pencarian, filter, dan dialog semuanya ikut
    val named = remember(all, rev) {
        all.map { g ->
            g.copy(title = store.nameOf(g) ?: g.title, platform = store.platformOf(g), tags = store.tagsOf(g.id))
        }
    }

    val sorted = remember(named, rev, sort, query) {   // visible + pencarian, urut sesuai mode
        val q = query.trim()
        val list = named.filter {
            store.isVisible(it) && !store.isConcealed(it) && (q.isEmpty() || it.title.contains(q, ignoreCase = true))
        }
        when (sort) {
            SortMode.NAME -> list.sortedBy { it.title.lowercase() }
            SortMode.RECENT -> list.sortedWith(
                compareByDescending<Game> { store.last(it) }.thenBy { it.title.lowercase() })
            SortMode.ADDED -> list.sortedWith(
                compareByDescending<Game> { it.added }.thenBy { it.title.lowercase() })
            SortMode.MOST -> list.sortedWith(
                compareByDescending<Game> { store.total(it) }.thenBy { it.title.lowercase() })
        }
    }
    // status otomatis (S1): pernah dibuka lewat Hub atau punya waktu main -> Ongoing, selain itu Not Played
    val missing = remember(named, rev) { store.warnedMissing() }   // S3
    val statuses = remember(named, rev) { named.associate { it.id to StatusLogic.effective(store.manualStatus(it.id), store.everOpened(it)) } }
    // filter multi-pilih + grup per platform (H3); urutan di dalam grup mengikuti mode urut
    val onlyEmu = dev.nat.hub.ui.EmuApps.KEY in selection.tags
    val view = remember(sorted, selection, statuses, dev.nat.hub.ui.EmuApps.show, dev.nat.hub.ui.EmuApps.marked, dev.nat.hub.ui.EmuApps.unmarked, query) {
        // emulator: hanya itu saat pill-nya dipilih; kalau tidak, disembunyikan (pencarian tetap menemukannya)
        val listed = when {
            onlyEmu -> sorted.filter { dev.nat.hub.ui.EmuApps.isEmulator(it.id) }
            dev.nat.hub.ui.EmuApps.show || query.isNotBlank() -> sorted
            else -> sorted.filterNot { dev.nat.hub.ui.EmuApps.isEmulator(it.id) }
        }
        GroupFilter.apply(
            listed.map { GameFacts(it.id, it.platform, it.tags, statuses.getValue(it.id)) },
            selection.copy(tags = selection.tags - dev.nat.hub.ui.EmuApps.KEY), PLATFORMS.map { it.id },
        )
    }
    val byId = remember(sorted) { sorted.associateBy { it.id } }
    val shown = remember(view, byId) { view.groups.flatMap { grp -> grp.ids.mapNotNull { byId[it] } } }
    val totalMs = remember(named, rev) { named.filter { store.isTracked(it) && !store.isConcealed(it) }.sumOf { store.total(it) } }
    val todayMs = remember(named, rev) {   // H1: hari kalender (S5), hanya game yang terlihat
        store.dayTotal(java.time.LocalDate.now(), named.filter { store.isVisible(it) && !store.isConcealed(it) }.flatMap { it.timeIds })
    }
    val hero = remember(named, rev) { dev.nat.hub.ui.lastPlayed(named, store) }   // H2: Play Again?
    // S4c: Brankas. Sesi hanya di memori; terkunci saat layar mati, app lama di latar, atau idle (VaultSession).
    var showPin by remember { mutableStateOf(false) }
    var showVault by remember { mutableStateOf(false) }
    var showVaultSettings by remember { mutableStateOf(false) }
    // F4.6: cadangan dan pulihkan (SAF)
    var backupBusy by remember { mutableStateOf(false) }
    var backupMsg by remember { mutableStateOf<String?>(null) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            backupBusy = true
            scope.launch {
                backupMsg = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { BackupIO.write(ctx, store, uri).message }
                backupBusy = false
            }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) restoreUri = uri }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    androidx.compose.runtime.DisposableEffect(Unit) {
        val owner = ctx as androidx.activity.ComponentActivity
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            when (ev) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> vault.toBackground(System.currentTimeMillis())
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    vault.toForeground(System.currentTimeMillis())
                    if (!vault.isOpen(System.currentTimeMillis())) showVault = false
                }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs)
        val off = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context?, i: android.content.Intent?) { vault.screenOff(); showVault = false; showPin = false }
        }
        androidx.core.content.ContextCompat.registerReceiver(
            ctx, off, android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { owner.lifecycle.removeObserver(obs); ctx.unregisterReceiver(off) }
    }
    androidx.compose.runtime.LaunchedEffect(showVault) {
        while (showVault) { kotlinx.coroutines.delay(1_000); if (!vault.isOpen(System.currentTimeMillis())) showVault = false }
    }
    val onTitleTap: () -> Unit = {
        scope.launch { gridState.animateScrollToItem(0) }   // satu ketukan = gulir ke atas; tiga ketukan beruntun = trigger Brankas
        when (vault.onTitleTap(System.currentTimeMillis())) {
            dev.nat.hub.core.VaultController.Entry.OPEN -> showVault = true
            dev.nat.hub.core.VaultController.Entry.NEED_PIN -> showPin = true
            else -> Unit
        }
    }
    val pendingCount = remember(named, rev) { named.count { store.isPending(it) } }

    fun openHistoryAll() {
        history = ctx.getString(R.string.all_games) to named.filter { store.isVisible(it) && !store.isConcealed(it) }.flatMap { it.timeIds }
    }

    // opsi filter: platform (bukan per emulator), tag kustom, status; "Belum ditag" bila ada game tanpa platform
    val visible = named.filter { store.isVisible(it) && !store.isConcealed(it) }
    val platOrder = PLATFORMS.map { it.id }
    val platOptions = visible.mapNotNull { it.platform }.distinct()
        .sortedBy { id -> platOrder.indexOf(id).let { if (it < 0) 999 else it } }
    val tagOptions = visible.flatMap { it.tags }.distinct().sorted()
    val statusOptions = Status.values().filter { s -> visible.any { statuses[it.id] == s } }
    val hasNone = visible.any { it.platform == null }
    LaunchedEffect(platOptions, tagOptions, statusOptions, hasNone) {
        selection = FilterNav.sanitize(selection, platOptions.toSet(), tagOptions.toSet() + statusOptions.map { it.key } + dev.nat.hub.ui.EmuApps.KEY, hasNone)
    }

    // N1/N2: dua halaman (Home, Dashboard); tombol mengambang bisa dimatikan di Pengaturan (F4)
    val pager = rememberPagerState(pageCount = { 2 })
    var navButtons by remember { mutableStateOf(store.p.getBoolean("navButtons", true)) }
    remember { store.p.getBoolean("names", true).also { dev.nat.hub.ui.GridPrefs.names = it } }
    remember { dev.nat.hub.ui.EmuApps.load(store.p) }
    remember { store.p.getBoolean("docked", false).also { dev.nat.hub.ui.BarPrefs.docked = it } }
    val hideBar = remember { dev.nat.hub.ui.HideOnScroll() }
    var gridTop by remember { mutableStateOf(0) }
    var askPerm by remember {   // popup izin: otomatis sekali saja, setelahnya lewat tombol i
        mutableStateOf(!store.p.getBoolean("permAsked", false) && (!Environment.isExternalStorageManager() || !Usage.granted(ctx)))
    }
    SideEffect { UiGate.typing = searching }
    BackHandler(enabled = pager.currentPage != 0 && !searching) { scope.launch { pager.animateScrollToPage(0) } }

    // pintasan gamepad/keyboard dari Activity
    LaunchedEffect(Unit) {
        keys.collect { k ->
            when (k) {
                "search" -> searching = true
                "escape" -> if (searching) { searching = false; query = "" }
                "view" -> showView = true
                "manage" -> { settingsStart = "manage"; showSettings = true }
                "vault_open" -> showVault = true
                "vault_pin" -> showPin = true
                "prev", "next", "page1", "page2" -> {   // N2: pindah halaman (nonaktif saat pencarian)
                    PageNav.target(pager.currentPage, pager.pageCount, k, searching)?.let { scope.launch { pager.animateScrollToPage(it) } }
                }
            }
        }
    }

    // begitu gamepad/keyboard dipakai, fokus mulai dari game pertama
    val focusFirst = remember { FocusRequester() }
    LaunchedEffect(padMode) {
        if (padMode && shown.isNotEmpty() && !searching) {
            delay(60)
            runCatching { focusFirst.requestFocus() }
        }
    }

    // layout adaptif: HP portrait = header di atas; HP landscape, tablet, dan jendela DeX = rail di kiri
    val wide = windowClass() != WindowClass.COMPACT
    val tallEnough = LocalConfiguration.current.screenHeightDp >= 480
    val minCell = if (layout == LayoutMode.COVER) (if (wide) 140.dp else 104.dp) else (if (wide) 104.dp else 80.dp)

    Box(Modifier.fillMaxSize().nestedScroll(hideBar)) {
    Row(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (wide) {
            NavigationRail(containerColor = Color.Transparent, windowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp)) {
                Spacer(Modifier.height(8.dp))
                hero?.let { (g, v) ->
                    dev.nat.hub.ui.PlaySquircle(g, store, coverRev, 56.dp, Modifier.clickable {
                        if (!openGame(ctx, g, store, v)) toast(ctx, R.string.toast_open_failed, g.title)
                    })
                }
                RailItem(Icons.Outlined.Home, stringResource(R.string.nav_home), tallEnough, selected = pager.currentPage == 0) { scope.launch { pager.animateScrollToPage(0) } }
                RailItem(Icons.Outlined.Dashboard, stringResource(R.string.nav_dashboard), tallEnough, selected = pager.currentPage == 1) { scope.launch { pager.animateScrollToPage(1) } }
                RailItem(Icons.Outlined.Search, stringResource(R.string.action_search), tallEnough) { searching = true }
                RailItem(Icons.Outlined.Settings, stringResource(R.string.nav_settings), tallEnough) { showSettings = true }
            }
        }
        HorizontalPager(
            state = pager, userScrollEnabled = !searching,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) { page ->
        if (page == 1) DashboardScreen(
            entries = remember(named, rev) { store.dailyEntries() },
            ids = remember(named, rev) { named.filter { store.isTracked(it) && !store.isConcealed(it) }.flatMap { it.timeIds }.toSet() },
            games = remember(named, rev) { named.filter { store.isVisible(it) && !store.isConcealed(it) } },
            store = store, coverRev = coverRev,
            onOpenHistory = { g -> history = g.title to g.timeIds },
            onFilterHome = { sel -> selection = sel; scope.launch { pager.animateScrollToPage(0) } },
            onOpenAllHistory = { openHistoryAll() },
        ) else
        Column(Modifier.fillMaxSize()) {
            if (searching) {
                SearchField(query = query, onChange = { query = it }, onClose = { searching = false; query = "" })
            } else {
                HomeHeader(
                    wide = wide, todayMs = todayMs,
                    live = usageOk, showInfo = !storageOk || !usageOk, onInfo = { askPerm = true },
                    onSearch = { searching = true }, onHistory = { openHistoryAll() },
                    onSettings = { showSettings = true }, onTitleTap = onTitleTap,
                )
            }

            if (scanning && firstRun) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                Text(
                    stringResource(R.string.detect_progress), Modifier.padding(start = 16.dp, top = 4.dp),
                    style = MaterialTheme.typography.labelSmall, color = Muted,
                )
            }
            if (missing.isNotEmpty()) {
                Banner(ctx.resources.getQuantityString(R.plurals.banner_missing, missing.size, missing.size), stringResource(R.string.missing_view)) { settingsStart = "detect"; showSettings = true }
                MissingSeenEffect(store, missing) { rev++ }
            }
            if (pendingCount > 0) Banner(ctx.resources.getQuantityString(R.plurals.banner_pending, pendingCount, pendingCount), stringResource(R.string.action_review)) { settingsStart = "manage"; showSettings = true }


            CollectionBar(
                selection = selection, platforms = platOptions, tags = tagOptions,
                statuses = statusOptions, hasUntagged = hasNone, wide = wide,
                hasEmulators = visible.any { dev.nat.hub.ui.EmuApps.isEmulator(it.id) }, onChange = { selection = it },
            )
            if (firstRun && shown.isEmpty() && query.isBlank()) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(stringResource(R.string.first_run_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(Space.sm))
                    Text(stringResource(R.string.first_run_body), color = Muted, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(Space.lg))
                    Button(onClick = { scanReq++ }) { Text(stringResource(R.string.detect_games)) }
                }
            } else if (shown.isEmpty()) {
                Text(
                    when {
                        query.isNotBlank() -> stringResource(R.string.empty_no_results, query.trim())
                        FilterNav.count(selection) > 0 -> stringResource(R.string.empty_no_match)
                        else -> stringResource(R.string.empty_no_games)
                    },
                    Modifier.padding(20.dp), color = Muted, style = MaterialTheme.typography.bodyMedium,
                )
            }

            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minCell),   // H4: 4 kolom (compact)
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .onGloballyPositioned { gridTop = it.positionInRoot().y.toInt() }
                    .gridScrollbar(gridState),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = if (navButtons && !wide) 96.dp else 24.dp),
            ) {
                val tileItem: @Composable LazyGridItemScope.(Game) -> Unit = { g ->
                    Tile(
                        g = g, store = store, rev = rev, coverRev = coverRev, layout = layout,
                        onOpen = {
                            if (g.variants.size > 1) variantFor = g
                            else if (!openGame(ctx, g, store)) toast(ctx, R.string.toast_open_failed, g.title)
                        },
                        onPickCover = {
                            pickFor = g
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onRemoveCover = { Covers.delete(ctx, g.id); coverRev++ },
                        onRename = { renameFor = g },
                        onHistory = { history = g.title to g.timeIds },
                        onResetTime = { resetFor = g.title to g.timeIds },
                        onFindCover = { coverFor = g },
                        onTags = { tagFor = g },
                        onStatusChange = { rev++ },
                        onIgnore = { ignoreFor = g },
                        onHide = { hideFor = g },
                        onConceal = { store.setConcealed(g, true); rev++; toast(ctx, R.string.toast_concealed, g.title) },
                        focusRequester = if (g.id == shown.firstOrNull()?.id) focusFirst else null,
                    )
                }
                if (view.grouped) {
                    for (grp in view.groups) {
                        item(key = "grp:${grp.platform ?: "none"}", span = { GridItemSpan(maxLineSpan) }) {
                            GroupHeader(
                                title = grp.platform?.let { platformName(it) } ?: stringResource(R.string.filter_untagged),
                                count = grp.ids.size,
                            )
                        }
                        items(grp.ids.mapNotNull { byId[it] }, key = { it.id }) { g -> tileItem(g) }
                    }
                } else {
                    items(shown, key = { it.id }) { g -> tileItem(g) }
                }
            }

            if (padMode) PadHints()
        }
        }   // akhir HorizontalPager
    }
    // P2.2: kartu perubahan (folder game berubah), hanya di Home, di atas tombol navigasi
    val changeVisible = dev.nat.hub.core.ChangeNotice.visible(changeDirs, changeDismissed, scanning) && pager.currentPage == 0
    dev.nat.hub.ui.ChangeCard(
        visible = changeVisible, count = changeDirs.size,
        onReview = { showChangeList = true },
        onScan = { scanReq++ },
        onClose = { changeDismissed = dev.nat.hub.core.ChangeNotice.key(changeDirs) },
        modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = if (navButtons && !wide) 76.dp else 16.dp),
    )
    // P3.2: rename meragukan; antre di belakang kartu perubahan
    val asks = remember(rev, scanning) { RenameAskGlue.visible(store) }
    val ask = asks.firstOrNull { it.oldId !in askLater }
    if (ask != null && !changeVisible && !scanning && pager.currentPage == 0) {
        RenameAskCard(
            ask = ask, count = asks.count { it.oldId !in askLater },
            onChoose = { askOpen = true }, onLater = { askLater = askLater + ask.oldId },
            modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = if (navButtons && !wide) 76.dp else 16.dp),
        )
    }
    if (askOpen && ask != null) {
        RenameAskDialog(
            ask = ask,
            onYes = { c -> RenameAskGlue.accept(store, ctx, ask, c, all.mapTo(HashSet()) { it.id }); askOpen = false; rev++; coverRev++ },
            onNo = { RenameAskGlue.reject(store, ask); askOpen = false; rev++ },
            onLater = { askLater = askLater + ask.oldId; askOpen = false },
        )
    }
    // S4c-3: tombol gulir-ke-atas untuk layar sentuh/mouse: muncul setelah daftar tergulir, di kiri tab; hilang di Dashboard dan saat input gamepad
    val showUp by remember { androidx.compose.runtime.derivedStateOf { gridState.firstVisibleItemIndex > 0 } }
    val upVisible = showUp && pager.currentPage == 0 && !padMode
    val onUp: () -> Unit = { scope.launch { gridState.animateScrollToItem(0) } }
    val playLast: () -> Unit = {
        hero?.let { (g, v) -> if (!openGame(ctx, g, store, v)) toast(ctx, R.string.toast_open_failed, g.title) }
    }
    if (pager.currentPage == 0 && !padMode) {
        dev.nat.hub.ui.ScrollDrop(showUp, onUp, Modifier.align(Alignment.TopCenter).offset { androidx.compose.ui.unit.IntOffset(0, gridTop) })
    }
    if (navButtons && !wide) {
        dev.nat.hub.ui.BottomBar(
            page = pager.currentPage, onSelect = { p -> scope.launch { pager.animateScrollToPage(p) } },
            last = hero?.first, store = store, coverRev = coverRev, onPlay = playLast,
            visible = hideBar.visible, modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
    }   // akhir Box

    if (showSettings) {
        val versionName = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
        SettingsScreen(
            missing = missing, versionName = versionName, scanning = scanning, startPage = settingsStart,
            onClose = { showSettings = false; settingsStart = "root" }, onView = { showView = true }, onDetect = { scanReq++ },
            covers = { mod ->
                dev.nat.hub.ui.CoverPage(
                    games = named.filter { it.kind == Kind.EMU && store.isVisible(it) && !store.isConcealed(it) },
                    store = store, rev = rev, coverRev = coverRev,
                    onChange = { rev++; coverRev++ }, onOpen = { coverFor = it }, modifier = mod,
                )
            },
            backupBusy = backupBusy, backupMessage = backupMsg,
            onBackup = { backupMsg = null; backupLauncher.launch(BackupIO.suggestedName(System.currentTimeMillis())) },
            onRestore = { backupMsg = null; restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
            manage = { mod, detailId, onDetail ->
                ManagePage(
                    games = named.filter { !store.isConcealed(it) }, store = store, rev = rev, coverRev = coverRev, detailId = detailId, onDetail = onDetail, modifier = mod,
                    actions = ManageActions(
                        onChange = { rev++ },
                        onResetAll = { resetFor = ctx.getString(R.string.all_games) to null },
                        onRename = { renameFor = it },
                        onTags = { tagFor = it },
                        onPickCover = {
                            pickFor = it
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onIgnore = { ignoreFor = it },
                        onRemove = { hideFor = it },
                        onResetTime = { resetFor = it.title to it.timeIds },
                        onConceal = { store.setConcealed(it, true); rev++ },
                    ),
                )
            },
        )
    }
    restoreUri?.let { u ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text(stringResource(R.string.restore_title)) },
            text = { Text(stringResource(R.string.restore_body)) },
            confirmButton = {
                TextButton(onClick = {
                    restoreUri = null
                    backupBusy = true
                    scope.launch {
                        val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { BackupIO.restore(ctx, store, u) }
                        backupBusy = false
                        if (r.ok) BackupIO.restart(ctx) else backupMsg = r.message
                    }
                }) { Text(stringResource(R.string.restore_confirm)) }
            },
            dismissButton = { TextButton(onClick = { restoreUri = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (showChangeList) dev.nat.hub.ui.ChangeListDialog(
        dirs = changeDirs, onScan = { showChangeList = false; scanReq++ }, onClose = { showChangeList = false },
    )
    if (showPin) dev.nat.hub.ui.PinDialog(
        fails = vault.gate.fails, hasRecovery = vault.config.recovery != null,
        onPin = { pin ->
            val a = vault.submitPin(pin, System.currentTimeMillis())
            vaultPrefs.saveGate(vault.gate)
            if (a.result == dev.nat.hub.core.VaultController.Result.OK || a.result == dev.nat.hub.core.VaultController.Result.NO_PIN) { showPin = false; showVault = true }
            a
        },
        onRecovery = { code ->
            val a = vault.submitRecovery(code, System.currentTimeMillis())
            vaultPrefs.saveGate(vault.gate)
            if (a.result == dev.nat.hub.core.VaultController.Result.OK) { vaultPrefs.save(vault.config); showPin = false; showVault = true }
            a
        },
        onDismiss = { showPin = false },
    )
    if (showVaultSettings) dev.nat.hub.ui.VaultSettingsDialog(
        vault = vault,
        onTouch = { vault.touch(System.currentTimeMillis()) },
        onChanged = { vaultPrefs.save(vault.config); vaultPrefs.saveGate(vault.gate) },
        onClose = { showVaultSettings = false },
    )
    if (showVault) dev.nat.hub.ui.VaultScreen(
        games = named.filter { dev.nat.hub.core.TrackingState.inVault(store.tracking(it), store.isConcealed(it)) },
        store = store, rev = rev, coverRev = coverRev,
        onTouch = { vault.touch(System.currentTimeMillis()) },
        onBack = { showVault = false },
        onLock = { vault.lock(); showVault = false },
        onOpen = { g ->
            vault.touch(System.currentTimeMillis())
            if (g.variants.size > 1) variantFor = g
            else if (!openGame(ctx, g, store)) toast(ctx, R.string.toast_open_failed, g.title)
        },
        onHistory = { g -> history = g.title to g.timeIds },
        onUnhide = { g -> store.setConcealed(g, false); rev++ },
        onSettings = { showVaultSettings = true },
    )
    dev.nat.hub.ui.PermissionGate(tick, askPerm) { askPerm = false; store.p.edit().putBoolean("permAsked", true).apply() }
    if (showView) {
        ViewDialog(
            sort = sort, layout = layout, orient = orient,
            onSort = { sort = it; store.put("sort", it) },
            onLayout = { layout = it; store.put("layout", it) },
            onOrient = { orient = it; store.put("orient", it) },
            buttons = navButtons,
            onButtons = { navButtons = it; store.p.edit().putBoolean("navButtons", it).apply() },
            onClose = { showView = false },
        )
    }
    variantFor?.let { g ->
        VariantDialog(
            g = g, store = store,
            onPick = { v ->
                variantFor = null
                if (!openGame(ctx, g, store, v)) toast(ctx, R.string.toast_open_failed, g.title)
            },
            onClose = { variantFor = null },
        )
    }
    renameFor?.let { g ->
        RenameDialog(
            g = g, hasCustom = store.nameOf(g) != null,
            onSave = { store.setName(g.id, it); rev++; renameFor = null },
            onClose = { renameFor = null },
        )
    }
    history?.let { (title, ids) ->
        HistoryDialog(title = title, ids = ids, store = store, onClose = { history = null })
    }
    tagFor?.let { g ->
        TagDialog(g = g, store = store, onChange = { rev++ }, onClose = { tagFor = null })
    }
    coverFor?.let { g ->
        CoverSearchDialog(g = g, store = store, onSaved = { rev++; coverRev++ }, onClose = { coverFor = null })
    }
    ignoreFor?.let { g ->
        AlertDialog(
            modifier = Modifier.padKeys(),
            onDismissRequest = { ignoreFor = null },
            title = { Text(stringResource(R.string.dlg_ignore_title, g.title)) },
            text = { Text(stringResource(R.string.dlg_ignore_msg)) },
            confirmButton = {
                TextButton(onClick = {
                    store.setIgnored(g, true)
                    rev++
                    ignoreFor = null
                    toast(ctx, R.string.toast_ignored)
                }) { Text(stringResource(R.string.action_ignore)) }
            },
            dismissButton = { TextButton(onClick = { ignoreFor = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    hideFor?.let { g ->
        AlertDialog(
            modifier = Modifier.padKeys(),
            onDismissRequest = { hideFor = null },
            title = { Text(stringResource(R.string.dlg_hide_title, g.title)) },
            text = { Text(stringResource(R.string.dlg_hide_msg)) },
            confirmButton = {
                TextButton(onClick = {
                    store.hideAndForget(g)
                    rev++
                    hideFor = null
                    toast(ctx, R.string.toast_hidden)
                }) { Text(stringResource(R.string.menu_hide)) }
            },
            dismissButton = { TextButton(onClick = { hideFor = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    resetFor?.let { (title, ids) ->
        AlertDialog(
            modifier = Modifier.padKeys(),
            onDismissRequest = { resetFor = null },
            title = { Text(stringResource(R.string.dlg_reset_title)) },
            text = {
                Text(
                    if (ids == null) stringResource(R.string.dlg_reset_all_msg)
                    else stringResource(R.string.dlg_reset_one_msg, title)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (ids == null) store.resetAllTime() else store.resetTime(ids)
                    rev++
                    resetFor = null
                }) { Text(stringResource(R.string.action_reset)) }
            },
            dismissButton = { TextButton(onClick = { resetFor = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

// ---------- komponen ----------

@Composable
private fun RailItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, showLabel: Boolean,
    selected: Boolean = false, onClick: () -> Unit,
) {
    NavigationRailItem(
        selected = selected, onClick = onClick,
        icon = { Icon(icon, contentDescription = label) },
        label = { Text(label) }, alwaysShowLabel = showLabel,
    )
}

@Composable
private fun HeaderIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(icon, contentDescription = desc)
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TextField(
        value = query, onValueChange = onChange, singleLine = true,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close)) } },
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
            .focusRequester(focus),
    )
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) }, shape = CircleShape)
}

@Composable
private fun Banner(text: String, action: String, onAction: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tile(
    g: Game, store: Store, rev: Int, coverRev: Int, layout: LayoutMode,
    onOpen: () -> Unit, onPickCover: () -> Unit, onRemoveCover: () -> Unit,
    onRename: () -> Unit, onHistory: () -> Unit, onResetTime: () -> Unit, onHide: () -> Unit,
    onFindCover: () -> Unit, onTags: () -> Unit, focusRequester: FocusRequester? = null, onStatusChange: () -> Unit = {}, onIgnore: () -> Unit = {}, onConceal: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    // gambar dimuat async + cache (tidak lagi di thread utama saat komposisi/scroll)
    val art = rememberTileArt(g, coverRev, layout == LayoutMode.COVER)
    val cover = art.cover
    val logo = art.logo
    val icon = art.icon
    val ms = remember(g.id, rev) { store.total(g) }
    val manual = remember(g.id, rev) { store.manualStatus(g.id) }
    val ignored = remember(g.id, rev) { store.isIgnored(g) }   // S5
    val status = remember(g.id, rev) { StatusLogic.effective(manual, store.everOpened(g)) }   // H7
    val roles = rememberGameRoles(g, store, coverRev)   // palet ikon (H6); null = fallback Material You
    var menu by remember { mutableStateOf(false) }

    // efek tekan: tile mengecil dan sudutnya "berubah bentuk", dengan pegas yang memantul
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()   // gamepad / D-pad / keyboard
    val hovered by interaction.collectIsHoveredAsState()   // mouse (DeX)
    val scale by animateFloatAsState(
        if (pressed) 0.93f else if (focused) 1.06f else if (hovered) 1.03f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 500f), label = "scale",
    )
    val isCover = layout == LayoutMode.COVER
    val radius by animateDpAsState(
        if (pressed) Radius.xs else Radius.md,
        spring(dampingRatio = 0.6f, stiffness = 500f), label = "radius",
    )

    // tanpa cover/ikon: kotak berwarna dari palet dinamis, dipilih stabil dari id
    val tint = listOf(
        cs.primaryContainer to cs.onPrimaryContainer,
        cs.secondaryContainer to cs.onSecondaryContainer,
        cs.tertiaryContainer to cs.onTertiaryContainer,
    )[Math.floorMod(g.id.hashCode(), 3)]
    val tinted = cover == null && (isCover || logo != null || icon == null)
    val bg = roles?.container ?: if (tinted) tint.first else cs.surfaceContainerHigh
    val onBg = roles?.onContainer ?: tint.second
    val ring = roles?.outline
    val artMod = Modifier.fillMaxWidth().aspectRatio(if (isCover) 2f / 3f else 1f)
    val iconMod = if (isCover) Modifier.size(56.dp) else Modifier.fillMaxSize()

    if (TileDiet.mode == 4) {   // uji: tile minimal = batas bawah biaya grid
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(64.dp).background(bg, RoundedCornerShape(Radius.md)))
            Text(g.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
        return
    }
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth()
                .then(if (TileDiet.mode >= 3) Modifier else Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
                .then(if (TileDiet.mode >= 1) Modifier else Modifier.clip(RoundedCornerShape(28.dp)))
                // X (gamepad) atau tombol Menu membuka menu, seperti long-press
                .onKeyEvent { e ->
                    if (e.type == KeyEventType.KeyUp && (e.key == Key.ButtonX || e.key == Key.Menu)) {
                        menu = true
                        true
                    } else false
                }
                // klik kanan (mouse / DeX) membuka menu
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent(PointerEventPass.Initial)
                            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                                menu = true
                                e.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .hoverable(interaction)
                .combinedClickable(
                    interactionSource = interaction, indication = null,
                    onClick = onOpen, onLongClick = { menu = true },
                )
                .padding(4.dp).background(cs.surfaceContainerLow, RoundedCornerShape(Radius.md)).padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                (if (TileDiet.mode >= 1) artMod.background(bg, RoundedCornerShape(radius))
                else artMod.clip(RoundedCornerShape(radius)).background(bg))
                    .then(if (focused) Modifier.border(3.dp, cs.primary, RoundedCornerShape(radius)) else Modifier)
                    .then(if (TileDiet.mode >= 1) Modifier.clip(RoundedCornerShape(radius)) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    !art.ready -> Unit   // belum dimuat: kotak kosong, tanpa kedip inisial
                    cover != null -> Image(
                        bitmap = remember(cover) { cover.asImageBitmap() }, contentDescription = null,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                    )
                    logo != null -> Image(
                        bitmap = remember(logo) { logo.asImageBitmap() }, contentDescription = null,
                        modifier = Modifier.fillMaxSize().padding(if (isCover) 12.dp else 6.dp),
                        contentScale = ContentScale.Fit,
                    )
                    icon != null && isCover -> dev.nat.hub.ui.GeneratedCover(icon, g.kind == Kind.J2ME)
                    icon != null -> Image(
                        bitmap = remember(icon) { icon.asImageBitmap() }, contentDescription = null,
                        modifier = iconMod, contentScale = ContentScale.Fit,
                        // ikon J2ME kecil: nearest-neighbor biar piksel tetap tajam
                        filterQuality = if (g.kind == Kind.J2ME) FilterQuality.None else FilterQuality.Medium,
                    )
                    else -> Text(
                        Initials.of(g.title),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = onBg,
                    )
                }
                if (ignored) {
                    Box(
                        Modifier.align(Alignment.BottomStart).padding(6.dp).size(22.dp).background(cs.surfaceContainerHighest, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.NotInterested, contentDescription = stringResource(R.string.menu_track), tint = cs.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    }
                }
                // nama disembunyikan: tampilkan saat fokus gamepad atau hover mouse
                if (!dev.nat.hub.ui.GridPrefs.names && (focused || hovered)) {
                    Text(
                        g.title, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall, color = cs.inverseOnSurface,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(cs.inverseSurface).padding(4.dp),
                    )
                }
            }
            if (dev.nat.hub.ui.GridPrefs.names) {
                Spacer(Modifier.height(Space.sm))
                Text(
                    g.title, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                )
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.padKeys()) {
            Text(g.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            if (g.kind == Kind.APP) {
                val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("hub", 0)
                DropdownMenuItem(
                    text = { Text(stringResource(if (dev.nat.hub.ui.EmuApps.isEmulator(g.id)) R.string.menu_emu_unmark else R.string.menu_emu_mark)) },
                    onClick = { menu = false; dev.nat.hub.ui.EmuApps.toggle(prefs, g.id) },
                )
            }
            if (g.kind == Kind.EMU) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_find_cover)) }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    onClick = { menu = false; onFindCover() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_change_cover)) }, leadingIcon = { Icon(Icons.Outlined.ImageIcon, null) },
                onClick = { menu = false; onPickCover() },
            )
            if (cover != null || logo != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_remove_cover)) }, leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                    onClick = { menu = false; onRemoveCover() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_tags)) }, leadingIcon = { Icon(Icons.Outlined.Tune, null) },
                onClick = { menu = false; onTags() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(if (manual == Status.FINISHED) R.string.menu_unmark_finished else R.string.menu_mark_finished)) },
                leadingIcon = { Icon(Icons.Outlined.Check, null) },
                onClick = {
                    menu = false
                    store.setManualStatus(g.id, if (manual == Status.FINISHED) null else Status.FINISHED)
                    onStatusChange()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(if (ignored) R.string.menu_track else R.string.menu_ignore)) },
                leadingIcon = { Icon(Icons.Outlined.NotInterested, null) },
                onClick = {
                    menu = false
                    if (ignored) { store.setIgnored(g, false); onStatusChange() } else onIgnore()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_rename)) }, leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                onClick = { menu = false; onRename() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.nav_history)) }, leadingIcon = { Icon(Icons.Outlined.History, null) },
                onClick = { menu = false; onHistory() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_reset_time)) }, leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                onClick = { menu = false; onResetTime() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_conceal)) }, leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                onClick = { menu = false; onConceal() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_hide)) }, leadingIcon = { Icon(Icons.Outlined.VisibilityOff, null) },
                onClick = { menu = false; onHide() },
            )
        }
    }
}

// ---------- dialog ----------

@Composable
private fun VariantDialog(g: Game, store: Store, onPick: (Variant) -> Unit, onClose: () -> Unit) {
    val lastId = remember(g.id) { store.lastVariant(g.id) }
    val list = remember(g) { g.variants.sortedByDescending { it.id == lastId } }
    AlertDialog(
        modifier = Modifier.padKeys(),
        onDismissRequest = onClose,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) } },
        title = { Text(g.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                list.forEach { v ->
                    val t = store.total(v.id)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .clickable { onPick(v) }.padding(horizontal = 8.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(v.label, fontSize = 16.sp)
                            if (v.id == lastId) Text(stringResource(R.string.variant_last_used), fontSize = 12.sp, color = Muted)
                        }
                        if (t > 0) Text(fmt(t), fontSize = 13.sp, color = Muted)
                    }
                }
            }
        },
    )
}

@Composable
private fun RenameDialog(g: Game, hasCustom: Boolean, onSave: (String?) -> Unit, onClose: () -> Unit) {
    var text by remember(g.id) { mutableStateOf(g.title) }
    AlertDialog(
        modifier = Modifier.padKeys(),
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.menu_rename)) },
        text = {
            Column {
                OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (hasCustom) {
                    TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.rename_restore)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun HistoryDialog(title: String, ids: List<String>, store: Store, onClose: () -> Unit) {
    var weekly by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val bars = remember(weekly, ids) {
        if (!weekly) {
            (13 downTo 0).map { i ->
                val d = today.minusDays(i.toLong())
                d.dayOfMonth.toString() to store.dayTotal(d, ids)
            }
        } else {
            val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
            (7 downTo 0).map { i ->
                val s = monday.minusWeeks(i.toLong())
                "${s.dayOfMonth}/${s.monthValue}" to (0L until 7L).sumOf { k -> store.dayTotal(s.plusDays(k), ids) }
            }
        }
    }
    val max = (bars.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val todayMs = remember(ids) { store.dayTotal(today, ids) }
    val last7 = remember(ids) { (0L until 7L).sumOf { store.dayTotal(today.minusDays(it), ids) } }
    val last30 = remember(ids) { (0L until 30L).sumOf { store.dayTotal(today.minusDays(it), ids) } }

    AlertDialog(
        modifier = Modifier.padKeys(),
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_done)) } },
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.history_daily), !weekly) { weekly = false }
                    Chip(stringResource(R.string.history_weekly), weekly) { weekly = true }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth().height(132.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    bars.forEachIndexed { i, (label, ms) ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            val h = if (ms > 0) maxOf(4f, 100f * ms / max) else 0f
                            Box(
                                Modifier.fillMaxWidth().height(h.dp)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = if (i == bars.lastIndex) 1f else 0.45f)
                                    ),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(label, fontSize = 10.sp, color = Muted, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                SummaryRow(stringResource(R.string.history_today), todayMs)
                SummaryRow(stringResource(R.string.history_7d), last7)
                SummaryRow(stringResource(R.string.history_30d), last30)
                Text(
                    stringResource(R.string.history_note),
                    Modifier.padding(top = 12.dp), fontSize = 12.sp, color = Muted,
                )
            }
        },
    )
}

@Composable
private fun SummaryRow(label: String, ms: Long) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, Modifier.weight(1f), color = Muted)
        Text(fmt(ms), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ViewDialog(
    sort: SortMode, layout: LayoutMode, orient: OrientMode,
    onSort: (SortMode) -> Unit, onLayout: (LayoutMode) -> Unit, onOrient: (OrientMode) -> Unit,
    buttons: Boolean, onButtons: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val showHide: @Composable (Boolean) -> String = { stringResource(if (it) R.string.opt_show else R.string.opt_hide) }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize().padKeys(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.nav_view), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = onClose) { Text(stringResource(R.string.action_done)) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    OptionGroup(stringResource(R.string.opt_layout), LayoutMode.values().toList(), layout, { stringResource(it.labelRes) }, onLayout)
                    OptionGroup(stringResource(R.string.opt_names), listOf(true, false), dev.nat.hub.ui.GridPrefs.names, showHide) {
                        dev.nat.hub.ui.GridPrefs.names = it
                        ctx.getSharedPreferences("hub", 0).edit().putBoolean("names", it).apply()
                    }
                    OptionGroup(stringResource(R.string.opt_emu), listOf(true, false), dev.nat.hub.ui.EmuApps.show, showHide) {
                        dev.nat.hub.ui.EmuApps.show = it
                        ctx.getSharedPreferences("hub", 0).edit().putBoolean("showEmu", it).apply()
                    }
                    OptionGroup(stringResource(R.string.opt_sort), SortMode.values().toList(), sort, { stringResource(it.labelRes) }, onSort)
                    OptionGroup(stringResource(R.string.opt_orient), OrientMode.values().toList(), orient, { stringResource(it.labelRes) }, onOrient)
                    OptionGroup(stringResource(R.string.opt_bar), listOf(false, true), dev.nat.hub.ui.BarPrefs.docked,
                        { stringResource(if (it) R.string.bar_docked else R.string.bar_floating) }) {
                        dev.nat.hub.ui.BarPrefs.docked = it
                        ctx.getSharedPreferences("hub", 0).edit().putBoolean("docked", it).apply()
                    }
                    OptionGroup(stringResource(R.string.opt_nav_buttons), listOf(true, false), buttons, showHide, onButtons)
                    OptionGroup(
                        stringResource(R.string.opt_language), AppLanguage.Lang.values().toList(), AppLanguage.current(ctx),
                        { stringResource(it.labelRes) }, { AppLanguage.set(ctx, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> OptionGroup(title: String, options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    Text(title, color = Muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
    options.forEach { o ->
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onSelect(o) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = o == selected, onClick = null, modifier = Modifier.padding(start = 8.dp))
            Spacer(Modifier.size(10.dp))
            Text(label(o), fontSize = 15.sp, modifier = Modifier.padding(vertical = 10.dp))
        }
    }
}

@Composable
internal fun fmt(ms: Long): String {
    val m = ms / 60_000
    return when {
        m < 1 -> stringResource(if (ms > 0) R.string.dur_lt_1m else R.string.dur_0m)
        m < 60 -> stringResource(R.string.dur_m, m)
        else -> stringResource(R.string.dur_hm, m / 60, m % 60)
    }
}
