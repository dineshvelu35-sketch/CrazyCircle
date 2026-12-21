package com.crazycircle.truthordare.data

import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import java.util.TimeZone

/** Loads the offline challenge files from assets. Thread-safe; call [load] off the main thread. */
class ContentRepo(private val ctx: Context) {
    @Volatile var catalog: Catalog? = null
        private set
    @Volatile private var texts: Array<String> = emptyArray()
    @Volatile var lang: String = ""
        private set

    @Synchronized
    fun load(language: String) {
        if (catalog == null) {
            catalog = Catalog.parse(read("content/meta.tsv"))
        }
        if (language != lang || texts.isEmpty()) {
            texts = read("content/$language.txt").toTypedArray()
            lang = language
        }
    }

    private fun read(path: String): List<String> =
        ctx.assets.open(path).bufferedReader(Charsets.UTF_8).use { r -> r.readLines() }

    fun text(i: Int): String = texts.getOrNull(i) ?: ""

    companion object {
        val SUPPORTED = listOf("en", "ta", "te", "hi")

        /** The language used for content: the user's pick, or the phone's language if supported. */
        fun contentLang(pref: String): String {
            if (pref in SUPPORTED) return pref
            val sys = systemLocale().language
            return if (sys in SUPPORTED) sys else "en"
        }

        /** The phone's own language, even after the app switched Locale.getDefault(). */
        fun systemLocale(): Locale = android.content.res.Resources.getSystem().configuration.locales[0]

        fun today(): Long {
            val now = System.currentTimeMillis()
            return dayNumber(now, TimeZone.getDefault().getOffset(now))
        }
    }
}

object LocaleHelper {
    /** Applies the in-app language to a context (used by the activity and the notification receiver). */
    fun wrap(base: Context): Context {
        val pref = base.getSharedPreferences("crazycircle", Context.MODE_PRIVATE).getString("lang", "system")
        if (pref == null || pref !in ContentRepo.SUPPORTED) {
            Locale.setDefault(ContentRepo.systemLocale())
            return base
        }
        val locale = Locale(pref)
        Locale.setDefault(locale)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(locale)
        return base.createConfigurationContext(cfg)
    }
}
