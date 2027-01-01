package dev.nat.hub

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/** U3 — bahasa aplikasi. Android 13+ memakai pengaturan per-app milik sistem; di bawahnya disimpan sendiri. */
object AppLanguage {
    enum class Lang(val tag: String, val labelRes: Int) {
        SYSTEM("", R.string.lang_system), EN("en", R.string.lang_en), ID("id", R.string.lang_id)
    }

    private const val PREFS = "hub"
    private const val KEY = "lang"

    private fun of(tag: String): Lang {
        val first = tag.substringBefore(',').substringBefore('-')
        val code = if (first == "in") "id" else first
        return Lang.values().firstOrNull { it.tag == code } ?: Lang.SYSTEM
    }

    fun current(ctx: Context): Lang = of(
        if (Build.VERSION.SDK_INT >= 33) ctx.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
        else ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: "",
    )

    fun set(ctx: Context, lang: Lang) {
        if (lang == current(ctx)) return
        if (Build.VERSION.SDK_INT >= 33) {
            ctx.getSystemService(LocaleManager::class.java).applicationLocales =
                if (lang == Lang.SYSTEM) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(lang.tag)
        } else {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, lang.tag).apply()
            var c: Context = ctx
            while (c is ContextWrapper && c !is Activity) c = c.baseContext
            (c as? Activity)?.recreate()
        }
    }

    /** Dipanggil dari attachBaseContext. Di Android 13+ sistem sudah mengurusnya. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val lang = current(base)
        if (lang == Lang.SYSTEM) {
            Locale.setDefault(Resources.getSystem().configuration.locales[0])
            return base
        }
        val locale = Locale.forLanguageTag(lang.tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
