package dev.nat.hub.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import dev.nat.hub.Game
import dev.nat.hub.Kind
import dev.nat.hub.core.AppCacheCodec
import dev.nat.hub.core.AppCachePlan
import dev.nat.hub.core.AppEntry
import java.io.File
import java.util.Locale

/**
 * Pengganti scanApps() dengan cache di disk. Bagian mahal per app (loadLabel membuka resource APK,
 * getPackageInfo = panggilan binder) hanya dihitung untuk app baru/diperbarui; selebihnya dari cache.
 * Sidik jari = lokasi APK (berubah tiap app diperbarui). Cache dibuang bila bahasa sistem berganti (label ikut bahasa).
 * Hasil Game identik dengan scanApps() lama.
 */
object AppScanner {
    private const val FILE = "appcache.tsv"

    fun scan(ctx: Context): List<Game> {
        val pm = ctx.packageManager
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = pm.queryIntentActivities(q, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != ctx.packageName }

        val locale = Locale.getDefault().toLanguageTag()
        val file = File(ctx.filesDir, FILE)
        val decoded = AppCacheCodec.decode(runCatching { file.readText() }.getOrNull())?.takeIf { it.locale == locale }
        val cached = decoded?.entries ?: emptyMap()

        val current = LinkedHashMap<String, String>()
        for (ai in infos) current[ai.packageName] = ai.sourceDir.orEmpty()
        val plan = AppCachePlan.split(current, cached)
        val compute = plan.compute.toHashSet()

        val entries = ArrayList<AppEntry>(infos.size)
        for (ai in infos) {
            entries += if (ai.packageName in compute) {
                AppEntry(
                    ai.packageName, ai.loadLabel(pm).toString(),
                    runCatching { pm.getPackageInfo(ai.packageName, 0).firstInstallTime }.getOrDefault(0L),
                    current.getValue(ai.packageName),
                )
            } else cached.getValue(ai.packageName)
        }
        if (decoded == null || AppCachePlan.isDirty(current, plan, cached)) write(file, locale, entries)

        return infos.indices.map { i ->
            val ai = infos[i]
            val e = entries[i]
            val isGame = ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            Game("app:${ai.packageName}", e.label, Kind.APP, ai.packageName, isGame, e.added, platform = "android")
        }.sortedBy { it.title.lowercase() }
    }

    private fun write(file: File, locale: String, entries: List<AppEntry>) {
        runCatching {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(AppCacheCodec.encode(locale, entries))
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
    }
}
