package dev.nat.hub.core

/** F4.5 — sumber emulator bisa dibatasi ke subfolder tertentu (mis. PPSSPP hanya membaca folder PSP), karena folder ROM Hub bercampur dan ekstensi seperti .iso/.chd dipakai banyak sistem. */
object FolderRules {
    /** Kosong = tanpa batas. Selain itu: file harus berada di dalam (di tingkat mana pun) folder yang namanya ada di [folders], tanpa peduli huruf besar-kecil. Nama file sendiri tidak dihitung. */
    fun inFolders(rel: String, folders: Set<String>): Boolean {
        if (folders.isEmpty()) return true
        val dirs = rel.replace('\\', '/').split('/').dropLast(1)
        return dirs.any { d -> folders.any { it.equals(d, ignoreCase = true) } }
    }

    /** Platform dari nama subfolder (folder paling luar yang cocok menang, huruf besar-kecil bebas); null bila tidak ada yang cocok. */
    fun platformFor(rel: String, folderPlatform: Map<String, String>): String? {
        if (folderPlatform.isEmpty()) return null
        for (d in rel.replace('\\', '/').split('/').dropLast(1)) {
            folderPlatform.entries.firstOrNull { it.key.equals(d, ignoreCase = true) }?.let { return it.value }
        }
        return null
    }
}
