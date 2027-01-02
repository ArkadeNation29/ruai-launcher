package dev.nat.hub

import android.app.AppOpsManager
import dev.nat.hub.core.HubSession
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Penyimpanan kecil di SharedPreferences: waktu main, riwayat harian, pengaturan, daftar sembunyi/tambahan. */
class Store(ctx: Context) {
    val p = ctx.applicationContext.getSharedPreferences("hub", Context.MODE_PRIVATE)

    // --- waktu main (dicatat per id varian / package, ditotal per entri) ---
    fun total(id: String): Long = p.getLong("t:$id", 0L)
    fun last(id: String): Long = p.getLong("l:$id", 0L)
    fun total(g: Game): Long = g.timeIds.sumOf { total(it) }
    fun last(g: Game): Long = g.timeIds.maxOfOrNull { last(it) } ?: 0L

    fun add(id: String, ms: Long, endedAt: Long) {
        if (id in set("ig") || dev.nat.hub.ui.EmuApps.untracked(p, id)) return   // S5: diabaikan = tidak direkam
        p.edit().putLong("t:$id", total(id) + ms).putLong("l:$id", maxOf(last(id), endedAt)).apply()
    }

    // --- riwayat harian: "d:<epochDay>:<id>" -> ms. Sesi lewat tengah malam dipecah per hari. ---
    fun addDaily(id: String, start: Long, end: Long) {
        if (id in set("ig") || dev.nat.hub.ui.EmuApps.untracked(p, id)) return   // S5
        val zone = ZoneId.systemDefault()
        val e = p.edit()
        var cur = start
        while (cur < end) {
            val day = Instant.ofEpochMilli(cur).atZone(zone).toLocalDate()
            val next = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val stop = minOf(end, next)
            val key = "d:${day.toEpochDay()}:$id"
            e.putLong(key, p.getLong(key, 0L) + (stop - cur))
            cur = stop
        }
        e.apply()
    }

    fun dayTotal(day: LocalDate, ids: List<String>): Long =
        ids.sumOf { p.getLong("d:${day.toEpochDay()}:$it", 0L) }

    /** Seluruh riwayat harian mentah ("d:<epochDay>:<id>" -> ms); dibaca sekali oleh Dashboard. */
    fun dailyEntries(): Map<String, Long> =
        p.all.entries.mapNotNull { (k, v) -> if (k.startsWith("d:") && v is Long) k to v else null }.toMap()

    /** Dicatat saat game J2ME dibuka dari hub: semua game J2ME satu package, jadi ini penanda game yang mana. */
    fun markLaunch(id: String) {
        p.edit().putString("lastLaunchId", id).putLong("lastLaunchAt", System.currentTimeMillis()).apply()
    }

    // --- Play Again? (H2): hanya sesi dari game yang dibuka lewat Hub. Kunci memakai id waktu (varian). ---
    fun markHubOpen(timeId: String) {
        p.edit().putLong("hub:$timeId", System.currentTimeMillis()).apply()
    }

    /** Akhir sesi terakhir yang berasal dari peluncuran Hub, 0 bila belum ada. */
    fun hubSessionEnd(timeId: String): Long = p.getLong("hs:$timeId", 0L)

    /** S1: pernah dibuka lewat Hub (penanda peluncuran) atau sudah punya waktu main. */
    fun everOpened(g: Game): Boolean = g.timeIds.any { p.getLong("hub:$it", 0L) > 0L } || total(g) > 0L

    /** S1 — status manual (null = otomatis), disimpan sebagai `ms:<id>` = kunci Status. */
    fun manualStatus(id: String): dev.nat.hub.core.Status? = dev.nat.hub.core.StatusLogic.fromKey(p.getString("ms:$id", null))

    fun setManualStatus(id: String, s: dev.nat.hub.core.Status?) {
        p.edit().apply { if (s == null) remove("ms:$id") else putString("ms:$id", s.key) }.apply()
    }

    fun noteHubSession(timeId: String, start: Long, end: Long) {
        if (HubSession.isHubSession(p.getLong("hub:$timeId", 0L), start)) {
            p.edit().putLong("hs:$timeId", maxOf(hubSessionEnd(timeId), end)).apply()
        }
    }

    // --- varian terakhir yang dipilih per entri ---
    fun lastVariant(entryId: String): String? = p.getString("v:$entryId", null)
    fun setLastVariant(entryId: String, variantId: String) {
        p.edit().putString("v:$entryId", variantId).apply()
    }

    // --- nama kustom ---
    fun nameOf(g: Game): String? = p.getString("n:${g.id}", null)?.takeIf { it.isNotBlank() }
    fun setName(id: String, name: String?) {
        val e = p.edit()
        if (name.isNullOrBlank()) e.remove("n:$id") else e.putString("n:$id", name.trim())
        e.apply()
    }

    // --- pengaturan tampilan (enum disimpan sebagai nama) ---
    inline fun <reified T : Enum<T>> pref(key: String, def: T): T =
        runCatching { enumValueOf<T>(p.getString(key, def.name) ?: def.name) }.getOrDefault(def)

    fun put(key: String, v: Enum<*>) {
        p.edit().putString(key, v.name).apply()
    }

    // --- peta "kunci -> waktu" yang disimpan di prefs (dipakai pelacak untuk sesi yang sedang berjalan) ---
    fun loadMap(key: String): MutableMap<String, Long> {
        val m = HashMap<String, Long>()
        for (s in set(key)) {
            val i = s.indexOf('|')
            if (i > 0) s.substring(0, i).toLongOrNull()?.let { m[s.substring(i + 1)] = it }
        }
        return m
    }

    fun saveMap(key: String, m: Map<String, Long>) {
        p.edit().putStringSet(key, m.map { "${it.value}|${it.key}" }.toSet()).apply()
    }

    // --- atur ulang waktu main (total, terakhir main, riwayat harian) ---
    fun resetTime(ids: Collection<String>) {
        val e = p.edit()
        dev.nat.hub.core.TrackingKeys.toRemove(p.all.keys, ids.toSet()).forEach { e.remove(it) }
        e.apply()
    }

    fun resetAllTime() {
        val e = p.edit()
        for (k in p.all.keys) {
            if (k.startsWith("t:") || k.startsWith("l:") || k.startsWith("d:") || k.startsWith("hs:") || k.startsWith("hub:")) e.remove(k)
        }
        e.apply()
    }

    // --- platform (tag utama) dan tag kustom ---
    /** Platform efektif: pilihan user kalau ada ("-" = sengaja tanpa platform), kalau tidak hasil deteksi otomatis. */
    fun platformOf(g: Game): String? = when (val v = p.getString("pf:${g.id}", null)) {
        null -> g.platform
        "-" -> null
        else -> v
    }

    fun rawPlatform(id: String): String? = p.getString("pf:$id", null)

    fun setPlatformRaw(id: String, v: String?) {
        val e = p.edit()
        if (v == null) e.remove("pf:$id") else e.putString("pf:$id", v)
        e.apply()
    }

    fun tagsOf(id: String): Set<String> = set("ut:$id")

    fun setTags(id: String, tags: Set<String>) {
        p.edit().putStringSet("ut:$id", tags.toSet()).apply()
    }

    // --- tampil/sembunyi ---
    private fun set(key: String): Set<String> = p.getStringSet(key, emptySet()) ?: emptySet()

    private fun toggle(key: String, v: String, on: Boolean) {
        val s = set(key).toMutableSet()   // salin: set bawaan prefs tidak boleh diubah
        if (on) s.add(v) else s.remove(v)
        p.edit().putStringSet(key, s).apply()
    }

    fun isVisible(g: Game): Boolean {
        val hidden = set("hidden")
        // id varian ikut dicek supaya pengaturan sembunyi dari versi lama tetap berlaku
        if (g.id in hidden || g.variants.any { it.id in hidden }) return false
        return g.kind == Kind.J2ME || g.isGameCategory || g.id in set("extra")
    }

    // --- S5: status pelacakan. DIKELUARKAN = himpunan "hidden" (perilaku Hide S2, dinamai ulang); DIABAIKAN = "ig": tetap terdaftar dan tampil tetapi
    // tidak dilacak dan tidak masuk statistik; DISEMBUNYIKAN = "hd": hanya hilang dari Home, status pelacakannya tidak berubah. ---
    private fun idsOf(g: Game): List<String> = listOf(g.id) + g.timeIds

    fun isIgnored(g: Game): Boolean {
        val ig = set("ig")
        return idsOf(g).any { it in ig } || dev.nat.hub.ui.EmuApps.untracked(p, g.id)
    }

    /** Mengabaikan menghapus data pelacakan yang sudah ada (waktu, riwayat, terakhir main); melacak lagi mulai dari nol. */
    fun setIgnored(g: Game, on: Boolean) {
        val ids = idsOf(g).toSet()
        if (on) resetTime(g.timeIds)
        p.edit().putStringSet("ig", if (on) set("ig") + ids else set("ig") - ids)
            .putStringSet("emuTrack", if (on) set("emuTrack") - g.id else set("emuTrack") + g.id).apply()
    }

    fun isConcealed(g: Game): Boolean = g.id in set("hd")

    fun setConcealed(g: Game, on: Boolean) {
        p.edit().putStringSet("hd", if (on) set("hd") + g.id else set("hd") - g.id).apply()
    }

    fun tracking(g: Game): dev.nat.hub.core.Tracking = dev.nat.hub.core.TrackingState.of(!isVisible(g), isIgnored(g))

    /** Dilacak: terdaftar sebagai game/aplikasi dan tidak diabaikan. Dipakai untuk perekaman waktu dan statistik. */
    fun isTracked(g: Game): Boolean = dev.nat.hub.core.TrackingState.records(tracking(g))

    /** S2 — Hide: hapus data tracking (waktu, riwayat harian, terakhir main, penanda pernah dibuka) lalu sembunyikan. Cover, nama, tag, platform tetap. */
    fun hideAndForget(g: Game) {
        resetTime(g.timeIds)
        setVisible(g, false)
    }

    fun setVisible(g: Game, on: Boolean) {
        toggle("hidden", g.id, !on)
        if (on) g.variants.forEach { toggle("hidden", it.id, false) }
        if (on && g.kind == Kind.APP && !g.isGameCategory) toggle("extra", g.id, true)
        toggle("pending", g.id, false)   // sudah diputuskan user
    }

    // --- game baru disembunyikan dulu sampai disetujui ---
    val autoHide: Boolean get() = p.getBoolean("autoHide", false)

    fun setAutoHide(on: Boolean, current: List<Game>) {
        val e = p.edit().putBoolean("autoHide", on)
        // saat dinyalakan, semua yang sudah ada dianggap lama (tidak ikut disembunyikan)
        if (on) e.putStringSet("known", set("known") + current.map { it.id })
        e.apply()
    }

    fun isPending(g: Game): Boolean = g.id in set("pending") && !isVisible(g)

    // --- S3: game hilang. Tahap 1 tanpa banner: peringatan hanya dicatat; data tracking baru terhapus setelah peringatan TERLIHAT ---
    fun entryMemos(): Map<String, dev.nat.hub.core.EntryMemo> = p.all.entries.mapNotNull { (k, v) ->
        if (k.startsWith("ke:") && v is String) dev.nat.hub.core.EntryMemo.decode(v)?.let { k.substring(3) to it } else null
    }.toMap()

    fun missingStates(): Map<String, dev.nat.hub.core.MissingState> = p.all.entries.mapNotNull { (k, v) ->
        if (k.startsWith("mc:") && v is String) dev.nat.hub.core.MissingCodec.decode(v)?.let { k.substring(3) to it } else null
    }.toMap()

    /** Catat judul + time id tiap entri yang terlihat (bahan pembersihan bila kelak hilang); menulis hanya yang berubah. */
    fun rememberEntries(games: List<Game>) {
        val old = entryMemos()
        val e = p.edit()
        var any = false
        val ge = set("ge")           // id entri yang dianggap game (dipantau untuk S3), hanya id
        val extra = set("extra")
        val addGe = HashSet<String>()
        for (g in games) {
            if (g.kind != Kind.APP || g.isGameCategory || g.id in extra || everOpened(g)) {
                if (g.id !in ge) addGe.add(g.id)
            }
            if (!everOpened(g)) {                                  // tanpa data: tidak perlu catatan judul
                if (g.id in old) { e.remove("ke:${g.id}"); any = true }
                continue
            }
            val m = dev.nat.hub.core.EntryMemo(g.title, g.timeIds)
            if (old[g.id] != m) { e.putString("ke:${g.id}", m.encode()); any = true }
        }
        if (addGe.isNotEmpty()) { e.putStringSet("ge", ge + addGe); any = true }
        if (any) e.apply()
    }

    fun orphanStates(): Map<String, dev.nat.hub.core.OrphanState> = p.all.entries.mapNotNull { (k, v) ->
        if (k.startsWith("mo:") && v is String) dev.nat.hub.core.OrphanCodec.decode(v)?.let { k.substring(3) to it } else null
    }.toMap()

    /**
     * Jalankan siklus pada hasil scan [present]; [health] per sumber (lihat missingHealth).
     * Entri yang dipantau = semua game (id) + yang bercatatan; yang sedang dalam tahap sisa data tidak dihitung ulang.
     * Mengembalikan id yang datanya dihapus dan id yang sisa datanya dibersihkan (pemanggil menghapus file cover-nya).
     */
    fun trackMissing(present: List<Game>, health: Map<String, Boolean>, nowMs: Long): dev.nat.hub.core.MissingRun {
        rememberEntries(present)
        val memos = entryMemos()
        val states = missingStates()
        val orphans = orphanStates()
        val ids = (set("ge") + memos.keys) - orphans.keys
        val presentIds = present.map { it.id }.toSet()
        val r = dev.nat.hub.core.MissingScan.process(ids, presentIds, health, states, nowMs)
        val o = dev.nat.hub.core.MissingScan.processOrphans(orphans, presentIds, health, r.suspect, nowMs)
        val nextOrphans = o.states + r.delete.associateWith { dev.nat.hub.core.OrphanState(0L, nowMs) }
        val e = p.edit()
        for (id in states.keys - r.states.keys) e.remove("mc:$id")
        for ((id, s) in r.states) if (states[id] != s) e.putString("mc:$id", dev.nat.hub.core.MissingCodec.encode(s))
        for (id in orphans.keys - nextOrphans.keys) e.remove("mo:$id")
        for ((id, s) in nextOrphans) if (orphans[id] != s) e.putString("mo:$id", dev.nat.hub.core.OrphanCodec.encode(s))
        e.apply()
        for (id in r.delete) wipeEntry(id, memos[id])
        for (id in o.purge) purgeMetadata(id, memos[id])
        return dev.nat.hub.core.MissingRun(r.delete, o.purge)
    }

    fun warnedMissing(): List<dev.nat.hub.core.MissingItem> = dev.nat.hub.core.MissingView.warned(missingStates(), entryMemos())

    /** Tandai peringatan [ids] sebagai terlihat (idempoten: hanya yang belum pernah terlihat yang berubah). */
    fun markMissingSeen(ids: Collection<String>, nowMs: Long) {
        val st = missingStates()
        val e = p.edit()
        var any = false
        for (id in ids) {
            val s = st[id] ?: continue
            val n = dev.nat.hub.core.MissingLifecycle.markWarningSeen(s, nowMs)
            if (n != s) { e.putString("mc:$id", dev.nat.hub.core.MissingCodec.encode(n)); any = true }
        }
        if (any) e.apply()
    }

    /** Hapus data tracking entri hilang dan catatan siklusnya; sisa data (cover/tag/status/nama/platform) menunggu tenggat sisa data. */
    fun wipeEntry(id: String, memo: dev.nat.hub.core.EntryMemo?) {
        memo?.let { resetTime(it.timeIds) }
        p.edit().remove("mc:$id").putStringSet("known", set("known") - id).apply()
    }

    /** Bersihkan sisa data sebuah entri (kunci prefs per id dan keanggotaan himpunan). File cover dihapus oleh pemanggil (butuh Context). */
    fun purgeMetadata(id: String, memo: dev.nat.hub.core.EntryMemo?) {
        val e = p.edit()
        for (k in listOf("ms:$id", "pf:$id", "ut:$id", "n:$id", "v:$id", "pal:$id", "ke:$id", "mc:$id", "mo:$id")) e.remove(k)
        val ids = setOf(id) + (memo?.timeIds ?: emptyList())
        for (name in listOf("hidden", "pending", "extra", "known", "ge", "ig", "hd")) e.putStringSet(name, set(name) - ids)
        e.apply()
        memo?.let { resetTime(it.timeIds) }
    }

    /** P3 — pindahkan data varian/entri yang berganti nama atau lokasi (lihat RenameKeys). */
    fun applyRenames(variantMoves: Map<String, String>, entryMoves: Map<String, String>) {
        if (variantMoves.isEmpty() && entryMoves.isEmpty()) return
        val ops = dev.nat.hub.core.RenameKeys.plan(p.all, variantMoves, entryMoves)
        val e = p.edit()
        for (k in ops.remove) e.remove(k)
        for ((k, v) in ops.put) when (v) {
            is Long -> e.putLong(k, v)
            is String -> e.putString(k, v)
            is Boolean -> e.putBoolean(k, v)
            is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
            else -> {}
        }
        e.apply()
    }

    fun registerNew(games: List<Game>) {
        val known = set("known")
        if (!p.getBoolean("knownInit", false)) {
            p.edit().putStringSet("known", games.map { it.id }.toSet()).putBoolean("knownInit", true).apply()
            return
        }
        val ids = games.filter { it.id !in known && (it.kind == Kind.J2ME || it.isGameCategory) }.map { it.id }
        if (ids.isEmpty()) return
        val e = p.edit().putStringSet("known", known + ids)
        if (autoHide) {
            e.putStringSet("hidden", set("hidden") + ids)
            e.putStringSet("pending", set("pending") + ids)
        }
        e.apply()
    }
}

object Usage {
    fun granted(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Baca event foreground/background sejak sync terakhir dan hitung sesi yang sudah selesai.
     * - App biasa: dihitung per package (jalan dari mana pun, tidak harus dari hub).
     * - Emulator: hanya game yang terakhir dibuka lewat hub yang mendapat waktunya.
     *
     * Idempoten: sesi yang sedang berjalan disimpan ("open"), sesi yang sudah dihitung dicatat ("done"),
     * dan pembacaan ulang event tidak menghitung dua kali. (Versi sebelumnya membaca ulang dari awal
     * sesi yang masih terbuka, sehingga sesi lain ikut terhitung berulang tiap hub dibuka.)
     */
    @Synchronized
    @Suppress("DEPRECATION")
    fun sync(ctx: Context, store: Store, watched: Set<String>) {
        if (!granted(ctx)) return
        val now = System.currentTimeMillis()
        val seen = store.p.getLong("evTs", 0L)
        if (seen <= 0L) {   // pertama kali (atau habis pembaruan): mulai dari sekarang
            store.p.edit().putLong("evTs", now).apply()
            return
        }
        val open = store.loadMap("open")   // "package/activity" -> waktu masuk foreground
        val done = store.loadMap("done")   // "package/activity" -> akhir sesi terakhir yang sudah dihitung
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        // baca sedikit ke belakang karena event kadang tercatat terlambat
        val events = usm.queryEvents(maxOf(0L, seen - 60_000L), now)
        val e = UsageEvents.Event()
        var last = seen

        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            last = maxOf(last, e.timeStamp)
            val pkg = e.packageName ?: continue
            if (pkg !in watched) continue
            val key = "$pkg/${e.className}"
            when (e.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    if (e.timeStamp > (done[key] ?: 0L)) open[key] = e.timeStamp
                }
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    val start = open.remove(key) ?: continue
                    credit(store, pkg, e.className, start, e.timeStamp)
                    done[key] = e.timeStamp
                }
            }
        }
        // sesi yang tidak pernah ditutup (event hilang) dibuang setelah 24 jam
        open.entries.removeAll { now - it.value > 24 * 3_600_000L }
        done.entries.removeAll { now - it.value > 7 * 24 * 3_600_000L }
        store.saveMap("open", open)
        store.saveMap("done", done)
        store.p.edit().putLong("evTs", last).apply()
    }

    private fun credit(store: Store, pkg: String, cls: String?, start: Long, end: Long) {
        val dur = minOf(end - start, 12 * 3_600_000L)   // batas wajar untuk satu sesi
        if (dur < 2_000) return   // abaikan buka-tutup sekilas
        val id = when {
            pkg == Jl.PKG -> {
                if (cls != Jl.MICRO) return
                launchedFor("j2me:", store, start) ?: return
            }
            EMU_SOURCES.any { it.pkg == pkg } -> {
                val src = EMU_SOURCES.first { it.pkg == pkg }
                if (src.trackClass != null && cls != src.trackClass) return   // abaikan menu/pustaka emulator
                launchedFor("emu:${src.id}:", store, start) ?: return
            }
            else -> "app:$pkg"
        }
        store.add(id, dur, end)
        store.addDaily(id, end - dur, end)
        store.noteHubSession(id, start, end)
    }

    /** Emulator menampung banyak game: pakai game yang terakhir dibuka lewat hub (dan cocok dengan emulatornya). */
    private fun launchedFor(prefix: String, store: Store, start: Long): String? {
        val launched = store.p.getString("lastLaunchId", null) ?: return null
        if (!launched.startsWith(prefix)) return null
        if (start < store.p.getLong("lastLaunchAt", 0L)) return null
        return launched
    }
}
