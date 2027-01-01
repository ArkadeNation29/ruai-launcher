package dev.nat.hub.core

import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Nilai satu kunci SharedPreferences, bertipe supaya bisa dipulihkan persis. */
sealed class PrefValue {
    data class Str(val v: String) : PrefValue()
    data class Lng(val v: Long) : PrefValue()
    data class Int32(val v: Int) : PrefValue()
    data class Bool(val v: Boolean) : PrefValue()
    data class Flt(val v: Float) : PrefValue()
    data class StrSet(val v: Set<String>) : PrefValue()
}

/** F4.6 — aturan isi cadangan GameRack. */
object BackupRules {
    const val FORMAT = 1
    const val APP = "dev.nat.hub"

    /** Cache yang dihitung ulang (palet warna ikon) tidak ikut cadangan. Konfigurasi Brankas (PIN) ada di berkas pref terpisah dan tidak pernah ikut. */
    val EXCLUDE_PREFIXES = listOf("pal:")
    fun includeKey(key: String): Boolean = EXCLUDE_PREFIXES.none { key.startsWith(it) }

    private val COVER_NAME = Regex("^[0-9a-f]{16}(\\.jpg|_logo\\.png)$")

    /** Nama berkas aman di dalam arsip: hanya cover/logo di files/covers (tanpa subfolder atau ".."); mengembalikan nama berkasnya atau null. */
    fun safeCoverName(entryName: String): String? {
        val n = entryName.replace('\\', '/')
        if (!n.startsWith("files/covers/")) return null
        val rest = n.removePrefix("files/covers/")
        return rest.takeIf { COVER_NAME.matches(it) }
    }
}

/** Format teks sederhana (tanpa JSON): satu baris per kunci, kolom dipisah tab, tab/baris-baru/backslash di-escape. */
object PrefsCodec {
    private fun esc(s: String): String = buildString {
        for (c in s) when (c) {
            '\\' -> append("\\\\")
            '\t' -> append("\\t")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(c)
        }
    }

    /** null bila ada urutan escape yang tidak dikenal. */
    private fun unesc(s: String): String? {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '\\') { sb.append(c); i++; continue }
            if (i + 1 >= s.length) return null
            when (s[i + 1]) {
                '\\' -> sb.append('\\')
                't' -> sb.append('\t')
                'n' -> sb.append('\n')
                'r' -> sb.append('\r')
                else -> return null
            }
            i += 2
        }
        return sb.toString()
    }

    /** [all] = hasil SharedPreferences.getAll(); tipe tak dikenal dilewati. Urut menurut kunci supaya hasilnya deterministik. */
    fun encode(all: Map<String, Any?>): String = buildString {
        append("#gamerack-prefs 1\n")
        for (key in all.keys.sorted()) {
            val k = esc(key)
            when (val v = all[key]) {
                is String -> append("s\t$k\t${esc(v)}\n")
                is Long -> append("l\t$k\t$v\n")
                is Int -> append("i\t$k\t$v\n")
                is Boolean -> append("b\t$k\t$v\n")
                is Float -> append("f\t$k\t$v\n")
                is Set<*> -> {
                    val items = v.filterIsInstance<String>().sorted()
                    append("ss\t$k\t${items.size}")
                    for (it in items) append("\t${esc(it)}")
                    append("\n")
                }
                else -> Unit
            }
        }
    }

    data class Decoded(val prefs: Map<String, PrefValue>, val skipped: Int)

    fun decode(text: String): Decoded {
        val out = LinkedHashMap<String, PrefValue>()
        var skipped = 0
        for (line in text.split("\n")) {
            if (line.isEmpty() || line.startsWith("#")) continue
            val cols = line.split("\t")
            val parsed = parseLine(cols)
            if (parsed == null) skipped++ else out[parsed.first] = parsed.second
        }
        return Decoded(out, skipped)
    }

    private fun parseLine(cols: List<String>): Pair<String, PrefValue>? {
        if (cols.size < 3) return null
        val key = unesc(cols[1]) ?: return null
        val v: PrefValue = when (cols[0]) {
            "s" -> PrefValue.Str(unesc(cols[2]) ?: return null)
            "l" -> PrefValue.Lng(cols[2].toLongOrNull() ?: return null)
            "i" -> PrefValue.Int32(cols[2].toIntOrNull() ?: return null)
            "b" -> PrefValue.Bool(when (cols[2]) { "true" -> true; "false" -> false; else -> return null })
            "f" -> PrefValue.Flt(cols[2].toFloatOrNull() ?: return null)
            "ss" -> {
                val n = cols[2].toIntOrNull() ?: return null
                if (cols.size != 3 + n) return null
                PrefValue.StrSet(cols.drop(3).map { unesc(it) ?: return null }.toSet())
            }
            else -> return null
        }
        return key to v
    }
}

/** Isi manifest.txt: identitas dan ringkasan cadangan. */
data class BackupManifest(
    val format: Int, val app: String, val versionName: String, val createdAt: Long, val prefCount: Int, val fileCount: Int,
) {
    fun encode(): String = "format=$format\napp=$app\nversionName=$versionName\ncreatedAt=$createdAt\nprefCount=$prefCount\nfileCount=$fileCount\n"

    companion object {
        fun decode(text: String): BackupManifest? {
            val m = text.lineSequence().mapNotNull { l -> l.indexOf('=').takeIf { it > 0 }?.let { l.substring(0, it) to l.substring(it + 1) } }.toMap()
            return BackupManifest(
                format = m["format"]?.toIntOrNull() ?: return null,
                app = m["app"] ?: return null,
                versionName = m["versionName"] ?: "",
                createdAt = m["createdAt"]?.toLongOrNull() ?: 0L,
                prefCount = m["prefCount"]?.toIntOrNull() ?: 0,
                fileCount = m["fileCount"]?.toIntOrNull() ?: 0,
            )
        }
    }
}

/**
 * Arsip cadangan (zip): manifest.txt, prefs.txt, lalu berkas di folder files/covers (cover dan logo). Urutan penting: pembaca memvalidasi manifest dan pref SEBELUM menyentuh berkas,
 * dan hanya berkas cover/logo bernama aman yang diteruskan (tidak ada path ".." atau subfolder).
 */
object BackupArchive {
    enum class Reason { NOT_BACKUP, NEWER_FORMAT, WRONG_APP, CORRUPT }
    class BadBackup(val reason: Reason) : Exception(reason.name)

    data class Loaded(val manifest: BackupManifest, val prefs: Map<String, PrefValue>, val skippedPrefs: Int)

    fun write(out: OutputStream, manifest: BackupManifest, prefsText: String, files: List<Pair<String, () -> InputStream>>) {
        ZipOutputStream(out).use { z ->
            z.putNextEntry(ZipEntry("manifest.txt")); z.write(manifest.encode().toByteArray(Charsets.UTF_8)); z.closeEntry()
            z.putNextEntry(ZipEntry("prefs.txt")); z.write(prefsText.toByteArray(Charsets.UTF_8)); z.closeEntry()
            for ((name, open) in files) {
                z.putNextEntry(ZipEntry(name))
                open().use { it.copyTo(z) }
                z.closeEntry()
            }
        }
    }

    /** Membaca arsip secara berurutan; [onFile] dipanggil untuk tiap cover/logo aman (stream tidak boleh ditutup oleh pemanggil). */
    fun read(input: InputStream, onFile: (name: String, data: InputStream) -> Unit): Loaded {
        try {
            val z = ZipInputStream(input)
            val first = z.nextEntry ?: throw BadBackup(Reason.NOT_BACKUP)
            if (first.name != "manifest.txt") throw BadBackup(Reason.NOT_BACKUP)
            val manifest = BackupManifest.decode(String(z.readBytes(), Charsets.UTF_8)) ?: throw BadBackup(Reason.NOT_BACKUP)
            if (manifest.app != BackupRules.APP) throw BadBackup(Reason.WRONG_APP)
            if (manifest.format > BackupRules.FORMAT) throw BadBackup(Reason.NEWER_FORMAT)
            val second = z.nextEntry ?: throw BadBackup(Reason.CORRUPT)
            if (second.name != "prefs.txt") throw BadBackup(Reason.CORRUPT)
            val decoded = PrefsCodec.decode(String(z.readBytes(), Charsets.UTF_8))
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory) continue
                val safe = BackupRules.safeCoverName(e.name) ?: continue
                onFile(safe, object : FilterInputStream(z) { override fun close() {} })
            }
            return Loaded(manifest, decoded.prefs, decoded.skipped)
        } catch (b: BadBackup) {
            throw b
        } catch (e: java.util.zip.ZipException) {
            throw BadBackup(Reason.NOT_BACKUP)
        }
    }
}
