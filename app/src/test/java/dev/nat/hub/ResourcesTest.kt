package dev.nat.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** U3 — penjaga i18n: kunci EN/ID sama, placeholder sama, tidak ada teks UI hardcode di kode. */
class ResourcesTest {
    private val res = File("src/main/res")
    private val src = File("src/main/java")

    /** "string:nama" / "plurals:nama" -> daftar teks. */
    private fun parse(f: File): Map<String, List<String>> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f)
        val out = linkedMapOf<String, List<String>>()
        val nodes = doc.documentElement.childNodes
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            if (n.nodeType != org.w3c.dom.Node.ELEMENT_NODE) continue
            val name = n.attributes.getNamedItem("name").nodeValue
            when (n.nodeName) {
                "string" -> out["string:$name"] = listOf(n.textContent)
                "plurals" -> {
                    val items = n.childNodes
                    out["plurals:$name"] = (0 until items.length).map { items.item(it) }
                        .filter { it.nodeName == "item" }.map { it.textContent }
                }
            }
        }
        return out
    }

    private val en get() = parse(File(res, "values/strings.xml"))
    private val id get() = parse(File(res, "values-in/strings.xml"))
    private val placeholder = Regex("%(\\d+\\$)?[sd]")

    @Test fun kunciEnDanIdSama() {
        assertEquals(en.keys.sorted(), id.keys.sorted())
    }

    @Test fun placeholderEnDanIdSama() {
        val e = en
        val i = id
        for (k in e.keys) {
            fun ph(l: List<String>) = l.flatMap { t -> placeholder.findAll(t).map { it.value.replace("%d", "%1\$d").replace("%s", "%1\$s") }.toList() }.toSet()
            assertEquals("placeholder $k", ph(e.getValue(k)), ph(i.getValue(k)))
        }
    }

    @Test fun tidakAdaStringKosong() {
        for ((k, v) in en + id) assertTrue("kosong: $k", v.all { it.isNotBlank() })
    }

    @Test fun pluralsEnPunyaOne_Other_IdPunyaOther() {
        val e = parse(File(res, "values/strings.xml")).filterKeys { it.startsWith("plurals:") }
        assertTrue(e.isNotEmpty())
        for ((k, v) in e) assertEquals("jumlah item $k di EN", 2, v.size)
    }

    @Test fun localesConfigMemuatEnDanId() {
        val t = File(res, "xml/locales_config.xml").readText()
        assertTrue(t.contains("android:name=\"en\""))
        assertTrue(t.contains("android:name=\"id\""))
    }

    @Test fun labelAppDariResource() {
        val t = File("src/main/AndroidManifest.xml").readText()
        assertTrue(t.contains("android:label=\"@string/app_name\""))
        assertTrue(t.contains("android:localeConfig=\"@xml/locales_config\""))
    }

    private val hardcoded = listOf(
        Regex("""\bText\(\s*"[^"]*\p{L}"""),
        Regex("""contentDescription\s*=\s*"[^"]*\p{L}"""),
        Regex("""\b(Chip|Banner|ChoiceRow|SectionLabel|SummaryRow|OptionGroup|Avail)\(\s*"[^"]*\p{L}"""),
        Regex("""\b(RailItem|HeaderIcon)\([^,]+,\s*"[^"]*\p{L}"""),
        Regex("""\btoast\(ctx,\s*""""),
        Regex("""^\s*ctx,\s*"[^"]*\s[^"]*\p{L}"""),   // kalimat (mengandung spasi) sebagai argumen Toast
        Regex("""placeholder\s*=\s*\{\s*Text\(\s*"[^"]*\p{L}"""),
    )

    @Test fun tidakAdaTeksUiHardcodeDiKode() {
        val bad = mutableListOf<String>()
        src.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            f.readLines().forEachIndexed { i, line ->
                val s = line.trim()
                if (s.startsWith("//") || s.startsWith("*") || s.startsWith("/*")) return@forEachIndexed
                if (hardcoded.any { it.containsMatchIn(line) }) bad += "${f.name}:${i + 1}: $s"
            }
        }
        assertTrue("Teks UI hardcode (pindahkan ke strings.xml):\n" + bad.joinToString("\n"), bad.isEmpty())
    }
}
