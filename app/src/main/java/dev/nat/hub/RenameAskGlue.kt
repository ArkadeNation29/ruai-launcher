package dev.nat.hub

import android.content.Context
import dev.nat.hub.core.AskCandidate
import dev.nat.hub.core.RenameAsk
import dev.nat.hub.core.RenameAsks
import dev.nat.hub.core.VariantRef

private const val KEY = "ra"

/** P3.2 — penyimpanan pertanyaan rename meragukan dan penerapan jawabannya. */
object RenameAskGlue {
    fun load(store: Store): List<RenameAsk> = RenameAsks.decode(store.p.getString(KEY, "") ?: "")

    private fun save(store: Store, asks: List<RenameAsk>) {
        store.p.edit().putString(KEY, RenameAsks.encode(asks)).apply()
    }

    /** Game rahasia tidak boleh muncul di kartu Home. */
    fun visible(store: Store): List<RenameAsk> {
        val secret = store.p.getStringSet("hd", emptySet()) ?: emptySet()
        return load(store).filter { a -> a.oldEntry !in secret && a.candidates.none { it.entry in secret } }
    }

    /** Dipanggil setelah pemindaian penuh, sesudah pemindahan otomatis. */
    fun record(store: Store, before: List<VariantRef>, after: List<VariantRef>, games: List<Game>) {
        if (after.isEmpty()) return
        val titles = games.associate { it.id to (store.p.getString("n:${it.id}", null) ?: it.title) }
        val all = store.p.all
        val has: (String, String) -> Boolean = { id, entry -> RenameAsks.hasData(all, id, entry) }
        val fresh = RenameAsks.find(before, after, titles, has)
        save(store, RenameAsks.prune(RenameAsks.merge(load(store), fresh), after.mapTo(HashSet()) { it.id }, has))
    }

    fun accept(store: Store, ctx: Context, ask: RenameAsk, chosen: AskCandidate, presentEntries: Set<String>) {
        val plan = RenameAsks.plan(ask, chosen, presentEntries)
        if (plan.entryMoves.isNotEmpty()) {
            // game "baru" bisa sudah disembunyikan otomatis menunggu persetujuan: lepas dulu, status lama yang dipakai
            val pending = store.p.getStringSet("pending", emptySet()) ?: emptySet()
            if (chosen.entry in pending) {
                val hidden = store.p.getStringSet("hidden", emptySet()) ?: emptySet()
                store.p.edit().putStringSet("pending", pending - chosen.entry).putStringSet("hidden", hidden - chosen.entry).apply()
            }
        }
        store.applyRenames(plan.variantMoves, plan.entryMoves)
        Renames.moveArt(ctx, plan.entryMoves)
        save(store, RenameAsks.resolve(load(store), ask.oldId, chosen.id))
    }

    fun reject(store: Store, ask: RenameAsk) = save(store, RenameAsks.resolve(load(store), ask.oldId, null))
}
