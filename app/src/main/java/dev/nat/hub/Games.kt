package dev.nat.hub

import android.content.ClipData
import android.content.ComponentName
import androidx.compose.runtime.Immutable
import androidx.annotation.StringRes
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.StrictMode
import android.provider.DocumentsContract
import android.util.LruCache
import androidx.core.content.FileProvider
import dev.nat.hub.core.FolderRules
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.security.MessageDigest

/** Semua yang spesifik ke JL-Mod ada di sini. Kalau emulator atau folder berubah, cukup edit blok ini. */
object Jl {
    const val ROOT = "/storage/emulated/0/JL-Mod/converted"
    const val PKG = "ru.woesss.j2meloader"
    const val CONFIG = "ru.playsoftware.j2meloader.config.ConfigActivity"
    const val MICRO = "javax.microedition.shell.MicroActivity"
}

enum class Kind { J2ME, EMU, APP }

enum class SortMode(@StringRes val labelRes: Int) {
    NAME(R.string.sort_name),
    RECENT(R.string.sort_recent),
    ADDED(R.string.sort_added),
    MOST(R.string.sort_most),
}

enum class LayoutMode(@StringRes val labelRes: Int) {
    ICON(R.string.layout_icon),
    COVER(R.string.layout_cover),
}

enum class OrientMode(@StringRes val labelRes: Int, val flag: Int) {
    AUTO(R.string.orient_auto, ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED),
    LANDSCAPE(R.string.orient_landscape, ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE),
    PORTRAIT(R.string.orient_portrait, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
}

/** Satu folder hasil konversi JL-Mod. Playtime dicatat per varian, ditotal per entri. */
@Immutable
data class Variant(
    val id: String, val label: String, val folder: String, val name: String = "",
    val size: Long = -1L, val mtime: Long = 0L, val head: String = "",   // P3: sidik jari berkas (-1 = bukan berkas)
)

@Immutable
data class Game(
    val id: String,              // J2ME: "j2me:<kunci judul>", APP: "app:<package>"
    val title: String,
    val kind: Kind,
    val ref: String,             // J2ME: folder varian pertama, APP: package
    val isGameCategory: Boolean = true,
    val added: Long = 0L,
    val variants: List<Variant> = emptyList(),
    val sourceName: String = "",   // nama emulator untuk entri EMU
    val platform: String? = null,  // id platform (tag utama); diisi deteksi otomatis, bisa ditimpa user
    val tags: Set<String> = emptySet(),
) {
    /** id yang dipakai untuk mencatat waktu main */
    val timeIds: List<String> get() = if (variants.isEmpty()) listOf(id) else variants.map { it.id }
}

// ---------- scan J2ME ----------

private val tagRegex = Regex("<[^>]*>")
private val spaces = Regex("\\s+")
// "240x320", "(240x320)", "[176×208]" dst
private val resRegex = Regex("""\(?\[?(?<!\d)(\d{2,4})\s*[xX×]\s*(\d{2,4})(?!\d)\]?\)?""")

private fun tidy(s: String) = s.replace(tagRegex, "").replace('_', ' ').trim()

/** Judul tanpa tag <...>, underscore, dan token resolusi. */
private fun clean(raw: String): String {
    val base = tidy(raw)
    val t = resRegex.replace(base, " ").replace(spaces, " ").trim().trim('-', ' ')
    return t.ifEmpty { base }
}

private data class RawGame(val folder: String, val title: String, val vendor: String, val added: Long)

/** Label varian: resolusi dari nama folder kalau semuanya ada dan unik, kalau tidak pakai nama folder. */
private fun variantLabels(folders: List<String>): List<String> {
    if (folders.size == 1) return folders
    val res = folders.map { f -> resRegex.find(f)?.let { "${it.groupValues[1]}×${it.groupValues[2]}" } }
    return if (res.all { it != null } && res.toSet().size == res.size) res.map { it!! } else folders
}

/**
 * Satu subfolder di JL-Mod/converted = satu varian. Folder dengan judul (tanpa resolusi) dan vendor
 * yang sama digabung jadi satu entri dengan beberapa varian.
 */
fun scanJ2me(): List<Game> {
    val dirs = File(Jl.ROOT).listFiles { f -> f.isDirectory } ?: return emptyList()
    val raws = dirs.map { d ->
        var name: String? = null
        var vendor = ""
        val conf = File(d, "converted.dex.conf")
        runCatching {
            conf.forEachLine { l ->
                val i = l.indexOf(':')
                if (i > 0) {
                    when (l.substring(0, i).trim()) {
                        "MIDlet-Name" -> name = l.substring(i + 1).trim()
                        "MIDlet-Vendor" -> vendor = l.substring(i + 1).trim()
                    }
                }
            }
        }
        val title = clean(name?.takeIf { it.isNotBlank() } ?: d.name)
        RawGame(d.name, title, vendor, if (conf.isFile) conf.lastModified() else d.lastModified())
    }
    return raws.groupBy { it.title.lowercase() + "|" + it.vendor.trim().lowercase() }
        .map { (key, list) ->
            val vs = list.sortedBy { it.folder.lowercase() }
            val labels = variantLabels(vs.map { it.folder })
            Game(
                id = "j2me:$key",
                title = vs.first().title,
                kind = Kind.J2ME,
                ref = vs.first().folder,
                added = vs.maxOf { it.added },
                variants = vs.mapIndexed { i, r -> Variant("j2me:${r.folder}", labels[i], r.folder) },
                platform = "j2me",
            )
        }
        .sortedBy { it.title.lowercase() }
}

// ---------- scan emulator (ROM) ----------

/** Satu emulator: paket + activity yang menerima ACTION_VIEW, dan ekstensi ROM yang ditanganinya. */
data class EmuSource(
    val id: String,
    val name: String,
    val pkg: String,
    val activity: String = "",
    val exts: Set<String> = emptySet(),
    /** Ekstensi yang dibuka lewat URI dokumen pohon SAF (image CD). Sisanya lewat FileProvider. */
    val treeExts: Set<String> = emptySet(),
    /** Bila tidak kosong: hanya file di dalam subfolder bernama ini (tanpa peduli huruf besar-kecil) yang dihitung; lihat FolderRules. */
    val folders: Set<String> = emptySet(),
    /** Nama subfolder -> id platform (tanpa peduli huruf besar-kecil); dipakai bila ekstensi tidak menentukan platform. */
    val folderPlatform: Map<String, String> = emptyMap(),
    /** Emulator yang dibuka lewat ekstra intent (Dolphin: AutoStartFile), bukan VIEW + URI. {path} diganti path absolut ROM. */
    val launchExtras: Map<String, String> = emptyMap(),
    /** Kirim ROM sebagai URI file:// mentah (butuh emulator dengan akses semua file). Cadangan bila FileProvider ditolak. */
    val fileUri: Boolean = false,
    /** Sumber tanpa pemindaian ROM: daftar "id|judul" di file ini (relatif ke ROM_ROOT). */
    val idFile: String? = null,
    /** Template deep link peluncuran; {id} diganti ID dari file. */
    val deepLink: String? = null,
    /** Kalau diisi, hanya activity ini yang dihitung sebagai waktu main (bukan menu/pustaka emulator). */
    val trackClass: String? = null,
    /** Ekstensi ROM -> id platform (deteksi otomatis untuk sumber berbasis folder). */
    val extPlatform: Map<String, String> = emptyMap(),
    /** Platform yang dicari saat mencari cover untuk game yang platform-nya belum diketahui. */
    val platforms: List<String> = emptyList(),
    /** Platform bawaan untuk sumber satu-sistem (mis. PPSSPP = PSP); dipakai bila ekstensi tidak menentukan platform. */
    val defaultPlatform: String? = null,
)

object Emu {
    /** Folder ROM (satu folder campur semua sistem). Nanti bisa dijadikan pengaturan. */
    const val ROM_ROOT = "/storage/emulated/0/Games"
    /** Pohon SAF yang sama dengan ROM_ROOT; emulator harus sudah punya izin ke folder ini. */
    const val TREE_ID = "primary:Games"
    const val EXT_STORAGE = "com.android.externalstorage.documents"
    val SKIP = setOf("saves", "save", "misc", "bios", "states", "screenshots", "cheats")
}

/**
 * Emulator yang sudah terbukti bisa dibuka dari luar. Menambah emulator = menambah satu baris di sini
 * (dan tes dulu lewat adb). Lemuroid memakai deep link + daftar ID dari file (ID internal database-nya
 * tidak bisa dibaca Hub, jadi dibuat dari shortcut yang di-pin).
 * PCE.emu: .cue/.ccd dilewati (butuh file .bin di sebelahnya), .sgx tidak ada di intent filter-nya.
 */
val EMU_SOURCES = listOf(
    EmuSource("pce", "PCE.emu", "com.PceEmu", "com.imagine.BaseActivity", setOf("pce", "chd"), treeExts = setOf("chd"),
        extPlatform = mapOf("pce" to "pce", "chd" to "pcecd"), platforms = listOf("pce", "pcecd")),
    // PPSSPP: URI FileProvider + izin baca sementara. URI dokumen SAF gagal ("content doesn't exist": PPSSPP tidak punya izin pohon folder Games). Bila FileProvider juga gagal, coba fileUri = true.
    // Hanya membaca subfolder PSP/PPSSPP di dalam folder ROM, karena .iso/.chd juga dipakai sistem lain. trackClass kosong: PPSSPP memakai satu activity.
    EmuSource(
        "ppsspp", "PPSSPP", "org.ppsspp.ppsspp", "org.ppsspp.ppsspp.PpssppActivity", setOf("iso", "cso", "pbp", "chd"),
        folders = setOf("psp", "ppsspp"),
        platforms = listOf("psp"), defaultPlatform = "psp",
    ),
    // Dolphin: MainActivity + ekstra AutoStartFile. Path mentah membuka EmulationActivity tapi layar hitam lalu keluar (Dolphin tanpa akses semua file); sekarang URI FileProvider + izin lewat ClipData.
    // Folder menentukan GameCube atau Wii.
    EmuSource(
        "dolphin", "Dolphin", "org.dolphinemu.dolphinemu", "org.dolphinemu.dolphinemu.ui.main.MainActivity",
        setOf("iso", "rvz", "gcm", "gcz", "ciso", "wbfs", "wad", "tgc"),
        folders = setOf("gamecube", "gc", "wii"),
        folderPlatform = mapOf("gamecube" to "gc", "gc" to "gc", "wii" to "wii"),
        extPlatform = mapOf("gcm" to "gc", "tgc" to "gc", "wbfs" to "wii", "wad" to "wii"),
        launchExtras = mapOf("AutoStartFile" to "{uri}"),
        trackClass = "org.dolphinemu.dolphinemu.activities.EmulationActivity",
        platforms = listOf("gc", "wii"),
    ),
    EmuSource(
        id = "lemuroid", name = "Lemuroid", pkg = "com.swordfish.lemuroid",
        idFile = "misc/lemuroid-ids.txt",
        deepLink = "lemuroid://com.swordfish.lemuroid/play-game/id/{id}",
        trackClass = "com.swordfish.lemuroid.app.mobile.feature.game.GameActivity",
        platforms = listOf("nes", "snes", "gb", "gbc", "gba", "sms", "md", "gg"),
    ),
)

fun emuSource(id: String): EmuSource = EMU_SOURCES.first { it.id == id }

private val bracketRegex = Regex("""\s*[(\[][^)\]]*[)\]]""")
private val tagGroupRegex = Regex("""[(\[]([^)\]]*)[)\]]""")

private data class RawRom(val rel: String, val base: String, val title: String, val tags: List<String>, val added: Long)

/**
 * Judul = nama tanpa ekstensi dan tanpa (…) atau […]. Entri sejudul dalam satu emulator digabung
 * jadi satu kartu; versinya dibedakan lewat isi tanda kurung (misalnya "NEC Avenue, Japan").
 */
fun scanEmu(): List<Game> {
    val root = File(Emu.ROM_ROOT)
    if (!root.isDirectory) return emptyList()
    val out = ArrayList<Game>()
    for (src in EMU_SOURCES) {
        val raws = if (src.idFile != null) romsFromIdFile(src, root) else romsFromFolder(src, root)
        for ((key, list) in raws.groupBy { it.title.lowercase() }) {
            val vs = list.sortedBy { it.rel.lowercase() }
            val labels = vs.map { r -> r.tags.joinToString(", ").ifEmpty { r.base } }
            val uniq = if (labels.toSet().size == labels.size) labels else vs.map { it.base }
            out.add(
                Game(
                    id = "emu:${src.id}:$key",
                    title = vs.first().title,
                    kind = Kind.EMU,
                    ref = src.id,
                    added = vs.maxOf { it.added },
                    variants = vs.mapIndexed { i, r -> Variant("emu:${src.id}:${r.rel}", uniq[i], r.rel, r.base) },
                    sourceName = src.name,
                    platform = src.extPlatform[File(vs.first().rel).extension.lowercase()] ?: FolderRules.platformFor(vs.first().rel, src.folderPlatform) ?: src.defaultPlatform,
                )
            )
        }
    }
    return out.sortedBy { it.title.lowercase() }
}

private fun rawRom(rel: String, base: String, added: Long): RawRom {
    val title = base.replace(bracketRegex, "").replace(spaces, " ").trim().ifEmpty { base }
    val tags = tagGroupRegex.findAll(base).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.toList()
    return RawRom(rel, base, title, tags, added)
}

/** Sumber yang ROM-nya dipindai dari folder (rel = path relatif ke ROM_ROOT). */
private fun romsFromFolder(src: EmuSource, root: File): List<RawRom> {
    val raws = ArrayList<RawRom>()
    fun walk(dir: File, depth: Int) {
        val kids = dir.listFiles() ?: return
        for (f in kids) {
            if (f.isDirectory) {
                if (depth < 2 && f.name.lowercase() !in Emu.SKIP) walk(f, depth + 1)
            } else if (f.extension.lowercase() in src.exts && FolderRules.inFolders(f.relativeTo(root).path, src.folders)) {
                raws.add(rawRom(f.relativeTo(root).path, f.nameWithoutExtension, f.lastModified()))
            }
        }
    }
    walk(root, 1)
    return raws
}

/** Sumber yang daftarnya dari file "id|judul" per baris (rel = ID). Judul tidak perlu cocok dengan nama file ROM. */
private fun romsFromIdFile(src: EmuSource, root: File): List<RawRom> {
    val f = File(root, src.idFile ?: return emptyList())
    if (!f.isFile) return emptyList()
    val added = f.lastModified()
    return runCatching {
        f.readLines().mapNotNull { line ->
            val i = line.indexOf('|')
            if (i <= 0) return@mapNotNull null
            val id = line.substring(0, i).trim()
            val label = line.substring(i + 1).trim()
            if (id.isEmpty() || !id.all { it.isDigit() } || label.isEmpty()) null else rawRom(id, label, added)
        }.distinctBy { it.rel }
    }.getOrDefault(emptyList())
}

// ---------- scan app ----------

/** Semua app yang punya ikon launcher. Mana yang tampil diatur lewat Store.isVisible. */
@Suppress("DEPRECATION")
fun scanApps(ctx: Context): List<Game> {
    val pm = ctx.packageManager
    val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(q, 0)
        .map { it.activityInfo.applicationInfo }
        .distinctBy { it.packageName }
        .filter { it.packageName != ctx.packageName }
        .map {
            val isGame = it.category == ApplicationInfo.CATEGORY_GAME ||
                (it.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val added = runCatching { pm.getPackageInfo(it.packageName, 0).firstInstallTime }.getOrDefault(0L)
            Game("app:${it.packageName}", it.loadLabel(pm).toString(), Kind.APP, it.packageName, isGame, added, platform = "android")
        }
        .sortedBy { it.title.lowercase() }
}

fun loadIcon(ctx: Context, g: Game): Bitmap? = runCatching {
    when (g.kind) {
        Kind.J2ME -> BitmapFactory.decodeFile("${Jl.ROOT}/${g.ref}/icon.png")
        Kind.EMU -> ctx.packageManager.getApplicationIcon(emuSource(g.ref).pkg).toBitmap(128, 128)
        Kind.APP -> ctx.packageManager.getApplicationIcon(g.ref).toBitmap(128, 128)
    }
}.getOrNull()

fun openGame(ctx: Context, g: Game, store: Store, v: Variant? = null): Boolean = runCatching {
    val intent = when (g.kind) {
        Kind.J2ME -> {
            val variant = v ?: g.variants.first()
            store.markLaunch(variant.id)
            store.markHubOpen(variant.id)
            store.setLastVariant(g.id, variant.id)
            Intent(Intent.ACTION_VIEW)
                .setComponent(ComponentName(Jl.PKG, Jl.CONFIG))
                // Uri.parse mentah (bukan Uri.fromFile): sama persis dengan intent yang JL-Mod kirim sendiri
                .setData(Uri.parse("${Jl.ROOT}/${variant.folder}"))
        }
        Kind.EMU -> {
            val variant = v ?: g.variants.first()
            store.markLaunch(variant.id)
            store.markHubOpen(variant.id)
            store.setLastVariant(g.id, variant.id)
            val src = emuSource(g.ref)
            val link = src.deepLink
            if (link != null) {
                // emulator dengan deep link sendiri (Lemuroid): kirim ID game-nya
                Intent(Intent.ACTION_VIEW, Uri.parse(link.replace("{id}", variant.folder))).setPackage(src.pkg)
            } else if (src.launchExtras.isNotEmpty()) {
                // emulator yang dibuka lewat ekstra (Dolphin: AutoStartFile = path file); intent MAIN ke activity utamanya, tanpa VIEW
                val rom = File(Emu.ROM_ROOT, variant.folder)
                // {path} = path absolut; {uri} = URI FileProvider. Izin baca sementara dibawa lewat ClipData karena ekstra string tidak membawa izin.
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", rom)
                Intent(Intent.ACTION_MAIN).setComponent(ComponentName(src.pkg, src.activity)).apply {
                    src.launchExtras.forEach { (k, v) -> putExtra(k, v.replace("{path}", rom.path).replace("{uri}", uri.toString())) }
                    if (src.launchExtras.values.any { "{uri}" in it }) {
                        clipData = ClipData.newRawUri("rom", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
            } else {
                val emuIntent = Intent(Intent.ACTION_VIEW).setComponent(ComponentName(src.pkg, src.activity))
                if (src.fileUri) {
                    // URI file:// mentah (emulator dengan akses semua file); pengecekan FileUriExposed dimatikan lewat kebijakan StrictMode kosong
                    StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().build())
                    emuIntent.setDataAndType(Uri.fromFile(File(Emu.ROM_ROOT, variant.folder)), "*/*")
                } else if (File(variant.folder).extension.lowercase() in src.treeExts) {
                    // image CD (CHD): emulator memuatnya lewat izin pohon folder SAF miliknya sendiri,
                    // jadi Hub cukup mengirim URI dokumen di pohon itu (tanpa flag grant)
                    val tree = DocumentsContract.buildTreeDocumentUri(Emu.EXT_STORAGE, Emu.TREE_ID)
                    val doc = DocumentsContract.buildDocumentUriUsingTree(tree, Emu.TREE_ID + "/" + variant.folder)
                    emuIntent.setDataAndType(doc, "*/*")
                } else {
                    // ROM biasa: Hub menyajikan satu file lewat FileProvider + izin baca sementara
                    val uri = FileProvider.getUriForFile(
                        ctx, "${ctx.packageName}.fileprovider", File(Emu.ROM_ROOT, variant.folder)
                    )
                    emuIntent.setDataAndType(uri, "*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                emuIntent
            }
        }
        Kind.APP -> {
            store.markHubOpen(g.id)
            ctx.packageManager.getLaunchIntentForPackage(g.ref)!!
        }
    }
    ctx.startActivity(intent)
}.isSuccess

// ---------- cover custom ----------

/** Cover pilihan user, disimpan (sudah diperkecil) di folder privat app. Kuncinya id entri. */
object Covers {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024) {   // ~24 MB
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun file(ctx: Context, id: String): File {
        val dir = File(ctx.filesDir, "covers").apply { mkdirs() }
        val h = MessageDigest.getInstance("SHA-1").digest(id.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(16)
        return File(dir, "$h.jpg")
    }

    fun load(ctx: Context, id: String): Bitmap? {
        cache.get(id)?.let { return it }
        val f = file(ctx, id)
        if (!f.isFile) return null
        return BitmapFactory.decodeFile(f.path)?.also { cache.put(id, it) }
    }

    fun save(ctx: Context, id: String, uri: Uri): Boolean = runCatching {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outHeight / (sample * 2) >= 720) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = cr.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, opts) }!!
        val s = minOf(1f, 720f / bmp.height)
        val out = if (s < 1f) {
            Bitmap.createScaledBitmap(bmp, maxOf(1, (bmp.width * s).toInt()), maxOf(1, (bmp.height * s).toInt()), true)
        } else bmp
        file(ctx, id).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        cache.remove(id)
        true
    }.getOrDefault(false)

    fun has(ctx: Context, id: String): Boolean = file(ctx, id).isFile

    /** Simpan gambar hasil unduhan (diperkecil seperti cover dari galeri). */
    fun saveBytes(ctx: Context, id: String, data: ByteArray): Boolean = runCatching {
        val bmp = BitmapFactory.decodeByteArray(data, 0, data.size)!!
        val s = minOf(1f, 720f / bmp.height)
        val out = if (s < 1f) {
            Bitmap.createScaledBitmap(bmp, maxOf(1, (bmp.width * s).toInt()), maxOf(1, (bmp.height * s).toInt()), true)
        } else bmp
        file(ctx, id).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        cache.remove(id)
        true
    }.getOrDefault(false)

    // ---- logo (PNG transparan) disimpan di samping cover ----
    fun logoFile(ctx: Context, id: String): File {
        val f = file(ctx, id)
        return File(f.parentFile, f.nameWithoutExtension + "_logo.png")
    }

    fun loadLogo(ctx: Context, id: String): Bitmap? {
        cache.get("L:$id")?.let { return it }
        val f = logoFile(ctx, id)
        if (!f.isFile) return null
        return BitmapFactory.decodeFile(f.path)?.also { cache.put("L:$id", it) }
    }

    fun saveLogoBytes(ctx: Context, id: String, data: ByteArray): Boolean = runCatching {
        val bmp = BitmapFactory.decodeByteArray(data, 0, data.size)!!
        val s = minOf(1f, 512f / bmp.width)
        val out = if (s < 1f) {
            Bitmap.createScaledBitmap(bmp, maxOf(1, (bmp.width * s).toInt()), maxOf(1, (bmp.height * s).toInt()), true)
        } else bmp
        logoFile(ctx, id).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        cache.remove("L:$id")
        true
    }.getOrDefault(false)

    /** Hapus cover dan logo. */
    fun delete(ctx: Context, id: String) {
        cache.remove(id)
        cache.remove("L:$id")
        file(ctx, id).delete()
        logoFile(ctx, id).delete()
    }
}
