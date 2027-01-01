package dev.nat.hub

import android.content.Context
import dev.nat.hub.core.Fp
import dev.nat.hub.core.RenamePlanner
import dev.nat.hub.core.VariantRef

/** P3 — menjalankan rencana pemindahan data setelah pemindaian: varian yang berganti nama/lokasi membawa waktu main, riwayat, tag, status, cover. */
object Renames {
    private fun refs(games: List<Game>): List<VariantRef> =
        games.flatMap { g -> g.variants.map { VariantRef(it.id, g.id, if (it.size > 0L) Fp(it.size, it.mtime, it.head) else null) } }

    fun apply(store: Store, ctx: Context, before: List<Game>, after: List<Game>) {
        if (before.isEmpty()) return
        val plan = RenamePlanner.build(refs(before), refs(after))
        if (plan.variantMoves.isNotEmpty()) {
            store.applyRenames(plan.variantMoves, plan.entryMoves)
            moveArt(ctx, plan.entryMoves)
        }
        RenameAskGlue.record(store, refs(before), refs(after), before + after)   // P3.2: sisanya ditanyakan
    }

    fun moveArt(ctx: Context, entryMoves: Map<String, String>) {
        for ((o, n) in entryMoves) {
            for ((from, to) in listOf(Covers.file(ctx, o) to Covers.file(ctx, n), Covers.logoFile(ctx, o) to Covers.logoFile(ctx, n))) {
                if (from.exists() && !to.exists()) from.renameTo(to)
            }
        }
    }
}
