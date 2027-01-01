package dev.nat.hub

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Penjaga build: aapt menolak tanda petik tunggal tanpa escape di teks string (harus \'), padahal unit test lain tidak menangkapnya. */
class StringEscapeTest {
    private val res = File("src/main/res")

    @Test fun tidakAdaApostrofTanpaEscapeDiTeksResource() {
        val files = res.listFiles { f -> f.isDirectory && f.name.startsWith("values") }!!.map { File(it, "strings.xml") }.filter { it.exists() }
        assertTrue("tidak menemukan strings.xml", files.isNotEmpty())
        val bad = mutableListOf<String>()
        for (f in files) f.readLines().forEachIndexed { i, line ->
            val body = line.substringAfter('>', "").substringBeforeLast("</", "")   // isi teks di antara tag, bukan atribut
            if (body.isNotEmpty() && Regex("(?<!\\\\)'").containsMatchIn(body)) bad.add("${f.parentFile?.name}/strings.xml:${i + 1}")
        }
        assertTrue("apostrof tanpa escape (tulis \\' atau ubah kalimat): $bad", bad.isEmpty())
    }
}
