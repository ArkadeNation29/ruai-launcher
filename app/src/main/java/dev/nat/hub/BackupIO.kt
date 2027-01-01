package dev.nat.hub

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import dev.nat.hub.core.BackupArchive
import dev.nat.hub.core.BackupManifest
import dev.nat.hub.core.BackupRules
import dev.nat.hub.core.PrefValue
import dev.nat.hub.core.PrefsCodec
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId

/**
 * F4.6 — cadangan dan pemulihan data GameRack ke satu berkas zip lewat Storage Access Framework: seluruh pref "hub" (waktu main, riwayat, tag, nama, platform,
 * status, daftar sembunyi) dan cover/logo buatan pengguna. Tidak memuat konfigurasi Brankas (PIN) maupun cache. Sebelum memulihkan, kondisi sekarang disimpan
 * otomatis ke folder data app (Android/data/dev.nat.hub/files/pre-restore.zip) sebagai jaga-jaga. Panggil [write] dan [restore] dari thread latar.
 */
object BackupIO {
    data class Outcome(val ok: Boolean, val message: String)

    fun suggestedName(now: Long): String {
        val t = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
        return "Ruai-backup-%04d%02d%02d-%02d%02d.zip".format(t.year, t.monthValue, t.dayOfMonth, t.hour, t.minute)
    }

    private fun versionName(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""

    private fun coverFiles(ctx: Context): List<File> =
        File(ctx.filesDir, "covers").listFiles()
            ?.filter { BackupRules.safeCoverName("files/covers/${it.name}") != null }?.sortedBy { it.name } ?: emptyList()

    /** Menulis cadangan ke [out]; mengembalikan (jumlah pengaturan, jumlah gambar). */
    private fun writeTo(ctx: Context, store: Store, out: OutputStream): Pair<Int, Int> {
        val prefs = store.p.all.filterKeys { BackupRules.includeKey(it) }
        val covers = coverFiles(ctx)
        val manifest = BackupManifest(BackupRules.FORMAT, BackupRules.APP, versionName(ctx), System.currentTimeMillis(), prefs.size, covers.size)
        BackupArchive.write(out, manifest, PrefsCodec.encode(prefs), covers.map { f -> "files/covers/${f.name}" to { f.inputStream() as InputStream } })
        return prefs.size to covers.size
    }

    fun write(ctx: Context, store: Store, uri: Uri): Outcome = try {
        val (n, m) = ctx.contentResolver.openOutputStream(uri, "w")!!.use { writeTo(ctx, store, it) }
        Outcome(true, ctx.getString(R.string.backup_done, n, m))
    } catch (e: Exception) {
        Outcome(false, ctx.getString(R.string.backup_fail, e.message ?: e.javaClass.simpleName))
    }

    fun restore(ctx: Context, store: Store, uri: Uri): Outcome {
        val tmp = File(ctx.cacheDir, "restore")
        tmp.deleteRecursively(); tmp.mkdirs()
        return try {
            // 1) baca dan validasi seluruh arsip ke folder sementara; belum ada yang diubah
            val loaded = ctx.contentResolver.openInputStream(uri)!!.use { input ->
                BackupArchive.read(input) { name, data -> File(tmp, name).outputStream().use { o -> data.copyTo(o) } }
            }
            // 2) jaga-jaga: simpan kondisi sekarang
            File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "pre-restore.zip").outputStream().use { writeTo(ctx, store, it) }
            // 3) ganti cover lalu pref (pref terakhir, dengan commit sinkron)
            val covers = File(ctx.filesDir, "covers").apply { mkdirs() }
            coverFiles(ctx).forEach { it.delete() }
            tmp.listFiles()?.forEach { it.copyTo(File(covers, it.name), overwrite = true) }
            val e = store.p.edit().clear()
            for ((k, v) in loaded.prefs) when (v) {
                is PrefValue.Str -> e.putString(k, v.v)
                is PrefValue.Lng -> e.putLong(k, v.v)
                is PrefValue.Int32 -> e.putInt(k, v.v)
                is PrefValue.Bool -> e.putBoolean(k, v.v)
                is PrefValue.Flt -> e.putFloat(k, v.v)
                is PrefValue.StrSet -> e.putStringSet(k, HashSet(v.v))
            }
            e.commit()
            Outcome(true, ctx.getString(R.string.restore_done, loaded.prefs.size))
        } catch (b: BackupArchive.BadBackup) {
            Outcome(false, ctx.getString(if (b.reason == BackupArchive.Reason.NEWER_FORMAT) R.string.restore_newer else R.string.restore_bad))
        } catch (e: Exception) {
            Outcome(false, ctx.getString(R.string.restore_fail, e.message ?: e.javaClass.simpleName))
        } finally {
            tmp.deleteRecursively()
        }
    }

    /** Memulai ulang proses supaya semua cache dalam memori (cover, palet, daftar) dibaca ulang dari data hasil pemulihan. */
    fun restart(ctx: Context) {
        val intent = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK) ?: return
        ctx.startActivity(intent)
        Handler(Looper.getMainLooper()).postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 300)
    }
}
