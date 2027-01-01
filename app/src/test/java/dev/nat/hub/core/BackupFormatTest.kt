package dev.nat.hub.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupFormatTest {
    private fun sample(): Map<String, Any?> = mapOf(
        "t:emu:lemuroid:Super Mario Bros." to 3_600_000L,
        "d:20400:j2me:Doom RPG" to 123_456_789_012L,
        "n:x" to "Nama\tdengan tab\ndan baris\r\\ backslash 🎮",
        "autoHide" to true, "navButtons" to false,
        "count" to 7, "ratio" to 0.65f,
        "hd" to setOf("a", "b\tc", "d\ne", ""),
        "ig" to emptySet<String>(),
        "pal:abc" to "cache",
    )

    @Test fun pulangPergiSemuaTipe() {
        val src = sample().filterKeys { BackupRules.includeKey(it) }
        val dec = PrefsCodec.decode(PrefsCodec.encode(src))
        assertEquals(0, dec.skipped)
        assertEquals(src.keys, dec.prefs.keys)
        assertEquals(PrefValue.Lng(3_600_000L), dec.prefs["t:emu:lemuroid:Super Mario Bros."])
        assertEquals(PrefValue.Str("Nama\tdengan tab\ndan baris\r\\ backslash 🎮"), dec.prefs["n:x"])
        assertEquals(PrefValue.Bool(true), dec.prefs["autoHide"])
        assertEquals(PrefValue.Int32(7), dec.prefs["count"])
        assertEquals(PrefValue.Flt(0.65f), dec.prefs["ratio"])
        assertEquals(PrefValue.StrSet(setOf("a", "b\tc", "d\ne", "")), dec.prefs["hd"])
        assertEquals(PrefValue.StrSet(emptySet()), dec.prefs["ig"])
    }

    @Test fun cachePaletTidakIkut() {
        assertFalse(BackupRules.includeKey("pal:x")); assertTrue(BackupRules.includeKey("t:x")); assertTrue(BackupRules.includeKey("hd"))
    }

    @Test fun hasilEncodeDeterministik() {
        assertEquals(PrefsCodec.encode(sample()), PrefsCodec.encode(sample().toSortedMap()))
    }

    @Test fun barisRusakDilewatiBukanMenggagalkanSemua() {
        val text = "#gamerack-prefs 1\ns\tok\thalo\nl\trusak\tbukan-angka\nzz\tx\ty\nb\tflag\tmungkin\nss\tset\t2\tsatu\ns\tlagi\tbagus\n"
        val d = PrefsCodec.decode(text)
        assertEquals(setOf("ok", "lagi"), d.prefs.keys)
        assertEquals(4, d.skipped)
    }

    @Test fun escapeTidakDikenalDitolak() {
        assertEquals(1, PrefsCodec.decode("s\tk\tabc\\x\n").skipped)
        assertEquals(1, PrefsCodec.decode("s\tk\tberakhir\\\n").skipped)
    }

    @Test fun manifestPulangPergi() {
        val m = BackupManifest(1, "dev.nat.hub", "1.0.3", 1_700_000_000_000L, 12, 3)
        assertEquals(m, BackupManifest.decode(m.encode()))
        assertNull(BackupManifest.decode("tidak ada kunci"))
    }

    @Test fun namaCoverAman() {
        assertEquals("0123456789abcdef.jpg", BackupRules.safeCoverName("files/covers/0123456789abcdef.jpg"))
        assertEquals("0123456789abcdef_logo.png", BackupRules.safeCoverName("files/covers/0123456789abcdef_logo.png"))
        assertNull(BackupRules.safeCoverName("files/covers/../../prefs.xml"))
        assertNull(BackupRules.safeCoverName("files/covers/sub/0123456789abcdef.jpg"))
        assertNull(BackupRules.safeCoverName("../files/covers/0123456789abcdef.jpg"))
        assertNull(BackupRules.safeCoverName("files/covers/NAMA.jpg"))
        assertNull(BackupRules.safeCoverName("/files/covers/0123456789abcdef.jpg"))
        assertNull(BackupRules.safeCoverName("files/other/0123456789abcdef.jpg"))
    }

    private fun archive(files: List<Pair<String, ByteArray>>, manifest: BackupManifest = BackupManifest(1, "dev.nat.hub", "1.0", 1L, 2, files.size)): ByteArray {
        val out = ByteArrayOutputStream()
        BackupArchive.write(out, manifest, PrefsCodec.encode(mapOf("a" to "1", "t:x" to 5L)), files.map { (n, b) -> n to { ByteArrayInputStream(b) } })
        return out.toByteArray()
    }

    @Test fun arsipPulangPergiDenganCover() {
        val a = byteArrayOf(1, 2, 3); val b = ByteArray(5000) { (it % 251).toByte() }
        val bytes = archive(listOf("files/covers/aaaaaaaaaaaaaaaa.jpg" to a, "files/covers/bbbbbbbbbbbbbbbb_logo.png" to b))
        val got = LinkedHashMap<String, ByteArray>()
        val loaded = BackupArchive.read(ByteArrayInputStream(bytes)) { n, d -> got[n] = d.readBytes() }
        assertEquals(PrefValue.Lng(5L), loaded.prefs["t:x"]); assertEquals(PrefValue.Str("1"), loaded.prefs["a"])
        assertEquals(setOf("aaaaaaaaaaaaaaaa.jpg", "bbbbbbbbbbbbbbbb_logo.png"), got.keys)
        assertArrayEquals(a, got["aaaaaaaaaaaaaaaa.jpg"]); assertArrayEquals(b, got["bbbbbbbbbbbbbbbb_logo.png"])
    }

    @Test fun berkasBerbahayaDilewati() {
        val bytes = archive(listOf("files/covers/../../evil.jpg" to byteArrayOf(9), "files/covers/cccccccccccccccc.jpg" to byteArrayOf(7)))
        val got = ArrayList<String>()
        BackupArchive.read(ByteArrayInputStream(bytes)) { n, d -> d.readBytes(); got.add(n) }
        assertEquals(listOf("cccccccccccccccc.jpg"), got)
    }

    private fun reasonOf(bytes: ByteArray): BackupArchive.Reason {
        try { BackupArchive.read(ByteArrayInputStream(bytes)) { _, d -> d.readBytes() }; fail("seharusnya ditolak") }
        catch (e: BackupArchive.BadBackup) { return e.reason }
        throw IllegalStateException()
    }

    @Test fun bukanZipDitolak() {
        assertEquals(BackupArchive.Reason.NOT_BACKUP, reasonOf("ini bukan zip".toByteArray()))
        assertEquals(BackupArchive.Reason.NOT_BACKUP, reasonOf(ByteArray(0)))
    }

    @Test fun appLainDitolak() {
        assertEquals(BackupArchive.Reason.WRONG_APP, reasonOf(archive(emptyList(), BackupManifest(1, "com.lain", "1", 1L, 0, 0))))
    }

    @Test fun formatLebihBaruDitolak() {
        assertEquals(BackupArchive.Reason.NEWER_FORMAT, reasonOf(archive(emptyList(), BackupManifest(99, "dev.nat.hub", "9", 1L, 0, 0))))
    }

    @Test fun zipTanpaManifestDitolak() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> z.putNextEntry(ZipEntry("prefs.txt")); z.write("s\tk\tv\n".toByteArray()); z.closeEntry() }
        assertEquals(BackupArchive.Reason.NOT_BACKUP, reasonOf(out.toByteArray()))
    }

    @Test fun prefsHilangDitolakSebelumBerkasDisentuh() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            z.putNextEntry(ZipEntry("manifest.txt")); z.write(BackupManifest(1, "dev.nat.hub", "1", 1L, 0, 1).encode().toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("files/covers/dddddddddddddddd.jpg")); z.write(byteArrayOf(1)); z.closeEntry()
        }
        var touched = false
        try { BackupArchive.read(ByteArrayInputStream(out.toByteArray())) { _, d -> d.readBytes(); touched = true }; fail() }
        catch (e: BackupArchive.BadBackup) { assertEquals(BackupArchive.Reason.CORRUPT, e.reason) }
        assertFalse(touched)
    }

    @Test fun arsipKosongTanpaCoverTetapValid() {
        val l = BackupArchive.read(ByteArrayInputStream(archive(emptyList()))) { _, d -> d.readBytes() }
        assertEquals(2, l.prefs.size)
    }
}
