package dev.nat.hub.core

/** S1 — status game. Saling meniadakan. [key] dipakai sebagai tag di filter (H3). */
enum class Status(val key: String) {
    NOT_PLAYED("status:not_played"),
    ONGOING("status:ongoing"),
    FINISHED("status:finished"),
}

object StatusLogic {
    /** Otomatis: belum pernah dibuka lewat Hub = Not Played, pernah = Ongoing. Finished tidak pernah otomatis. */
    fun auto(everOpened: Boolean): Status = if (everOpened) Status.ONGOING else Status.NOT_PLAYED

    /** Pilihan manual menang; kalau tidak ada, otomatis. Setelah Hide, [everOpened] sudah dihapus (S2) jadi hasilnya Not Played kecuali manual. */
    fun effective(manual: Status?, everOpened: Boolean): Status = manual ?: auto(everOpened)

    /** Kunci tersimpan -> status manual; kosong/tak dikenal = null (otomatis). */
    fun fromKey(key: String?): Status? = Status.values().firstOrNull { it.key == key }
}
