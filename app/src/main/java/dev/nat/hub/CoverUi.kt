package dev.nat.hub

import android.graphics.Bitmap
import androidx.compose.ui.res.stringResource
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import dev.nat.hub.core.Status
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

/** Filter chip: null = semua, "none" = belum punya platform, "p:<id>" = platform, "t:<tag>" = tag kustom. */
fun matchesTag(g: Game, f: String?): Boolean = when {
    f == null -> true
    f == "none" -> g.platform == null
    f.startsWith("p:") -> g.platform == f.substring(2)
    f.startsWith("t:") -> f.substring(2) in g.tags
    else -> true
}

// ---------- tag & platform ----------

@Composable
fun TagDialog(g: Game, store: Store, onChange: () -> Unit, onClose: () -> Unit) {
    var raw by remember(g.id) { mutableStateOf(store.rawPlatform(g.id)) }   // null = otomatis, "-" = tanpa platform
    var tags by remember(g.id) { mutableStateOf(store.tagsOf(g.id)) }
    var manual by remember(g.id) { mutableStateOf(store.manualStatus(g.id)) }   // S1: null = otomatis
    var input by remember(g.id) { mutableStateOf("") }

    fun choose(v: String?) {
        raw = v
        store.setPlatformRaw(g.id, v)
        onChange()
    }

    fun saveTags(t: Set<String>) {
        tags = t
        store.setTags(g.id, t)
        onChange()
    }

    fun chooseStatus(s: Status?) {
        manual = s
        store.setManualStatus(g.id, s)
        onChange()
    }

    AlertDialog(
        modifier = Modifier.padKeys(),
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_done)) } },
        title = { Text(stringResource(R.string.menu_tags)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(g.title, color = Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                SectionLabel(stringResource(R.string.label_platform))
                ChoiceRow(stringResource(R.string.platform_auto), raw == null) { choose(null) }
                PLATFORMS.forEach { p -> ChoiceRow(p.name, raw == p.id) { choose(p.id) } }
                ChoiceRow(stringResource(R.string.platform_none), raw == "-") { choose("-") }
                SectionLabel(stringResource(R.string.label_status))
                ChoiceRow(stringResource(R.string.status_auto), manual == null) { chooseStatus(null) }
                Status.values().forEach { s ->
                    val label = when (s) {
                        Status.NOT_PLAYED -> R.string.status_not_played
                        Status.ONGOING -> R.string.status_ongoing
                        Status.FINISHED -> R.string.status_finished
                    }
                    ChoiceRow(stringResource(label), manual == s) { chooseStatus(s) }
                }
                SectionLabel(stringResource(R.string.label_tag))
                if (tags.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tags.sorted().forEach { t ->
                            InputChip(
                                selected = false, onClick = { saveTags(tags - t) },
                                label = { Text(t) },
                                trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_remove), modifier = Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input, onValueChange = { input = it }, singleLine = true,
                        placeholder = { Text(stringResource(R.string.tag_new_hint)) }, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        val t = input.trim()
                        if (t.isNotEmpty()) saveTags(tags + t)
                        input = ""
                    }) { Text(stringResource(R.string.action_add)) }
                }
            }
        },
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(start = 8.dp))
        Spacer(Modifier.size(10.dp))
        Text(label, fontSize = 15.sp, modifier = Modifier.padding(vertical = 10.dp))
    }
}

// ---------- cari cover online (satu game) ----------

private fun decodePreview(data: ByteArray): Bitmap? = runCatching {
    val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(data, 0, data.size, b)
    var s = 1
    while (b.outWidth / (s * 2) >= 360) s *= 2
    BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = s })
}.getOrNull()

@Composable
fun CoverSearchDialog(g: Game, store: Store, onSaved: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember(g.id) { mutableStateOf(g.title) }
    var allSystems by remember(g.id) { mutableStateOf(false) }
    var run by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(ctx.getString(R.string.cover_searching)) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<Hit>?>(null) }   // null = sedang mencari
    val platforms = remember(g.id, allSystems) { Thumbs.searchPlatforms(g, allSystems) }

    LaunchedEffect(g.id, run, allSystems) {
        results = null
        error = null
        if (platforms.isEmpty()) {
            results = emptyList()
            return@LaunchedEffect
        }
        try {
            results = withContext(Dispatchers.IO) {
                val cands = Thumbs.search(ctx, g, query, platforms)
                status = ctx.getString(R.string.cover_fetching, cands.size)
                Thumbs.loadPreviews(cands)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: ctx.getString(R.string.cover_search_failed)
            results = emptyList()
        }
    }

    AlertDialog(
        modifier = Modifier.padKeys(),
        onDismissRequest = onClose,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) } },
        title = { Text(stringResource(R.string.cover_title)) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { run++ }) { Text(stringResource(R.string.action_search)) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = allSystems, onClick = { allSystems = !allSystems }, label = { Text(stringResource(R.string.cover_all_systems)) })
                    Text(
                        if (platforms.isEmpty()) "" else platforms.joinToString(", ") { it.name },
                        color = Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(12.dp))
                val res = results
                when {
                    res == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(12.dp))
                        Text(status, fontSize = 13.sp, color = Muted)
                    }
                    error != null -> Text(error ?: "", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    platforms.isEmpty() -> Text(
                        stringResource(R.string.cover_no_platform),
                        color = Muted, fontSize = 13.sp,
                    )
                    res.isEmpty() -> Text(
                        stringResource(R.string.cover_none_found),
                        color = Muted, fontSize = 13.sp,
                    )
                    else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(res, key = { "${it.cand.platform.id}|${it.cand.name}" }) { hit ->
                            CandCard(hit) {
                                scope.launch {
                                    val cand = hit.cand
                                    val (box, logo) = withContext(Dispatchers.IO) { Thumbs.fetchAssets(cand) }
                                    val okBox = box != null && withContext(Dispatchers.IO) { Covers.saveBytes(ctx, g.id, box) }
                                    val okLogo = logo != null && withContext(Dispatchers.IO) { Covers.saveLogoBytes(ctx, g.id, logo) }
                                    if (okBox || okLogo) {
                                        store.setPlatformRaw(g.id, cand.platform.id)   // pilihan sekaligus jadi tag platform
                                        onSaved()
                                        val saved = listOfNotNull(if (okBox) ctx.getString(R.string.asset_cover) else null, if (okLogo) ctx.getString(R.string.asset_logo) else null)
                                        Toast.makeText(
                                            ctx, ctx.getString(R.string.cover_saved, cand.platform.name, saved.joinToString(" + ")), Toast.LENGTH_SHORT,
                                        ).show()
                                    } else {
                                        Toast.makeText(ctx, ctx.getString(R.string.cover_download_failed), Toast.LENGTH_SHORT).show()
                                    }
                                    onClose()
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun CandCard(hit: Hit, onPick: () -> Unit) {
    val cand = hit.cand
    val bmp = remember(hit) { decodePreview(hit.preview) }
    Column(
        Modifier.width(124.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onPick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (bmp != null) {
                Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(cand.platform.name, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Avail(stringResource(R.string.cover_label), cand.hasCover)
            Avail(stringResource(R.string.logo_label), cand.hasLogo)
        }
        Text(cand.name, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** Penanda ketersediaan: tersedia = warna aksen, tidak ada = redup. */
@Composable
private fun Avail(label: String, has: Boolean) {
    Text(
        if (has) "$label ✓" else "$label ✗", fontSize = 11.sp,
        fontWeight = if (has) FontWeight.SemiBold else FontWeight.Normal,
        color = if (has) MaterialTheme.colorScheme.primary else Muted.copy(alpha = 0.6f),
    )
}

