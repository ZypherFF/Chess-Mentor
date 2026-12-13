package dev.chessmentor.app

import android.content.Context
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.i18n.Lang

/** Stores the chosen language and applies it to [L] (English is the default). */
class LanguageStore(context: Context) {
    private val prefs = context.getSharedPreferences("mentor_lang", Context.MODE_PRIVATE)

    fun load(): Lang = Lang.fromCode(prefs.getString("lang", null))

    fun save(lang: Lang) {
        prefs.edit().putString("lang", lang.code).apply()
        L.lang = lang
    }

    /** Called at process start, before any screen. */
    fun apply() { L.lang = load() }
}
