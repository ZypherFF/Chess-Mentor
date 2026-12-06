package dev.chessmentor.app

import android.content.Context
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.i18n.Lang

/** Guarda o idioma escolhido e o aplica no [L] (inglês é o padrão). */
class LanguageStore(context: Context) {
    private val prefs = context.getSharedPreferences("mentor_lang", Context.MODE_PRIVATE)

    fun load(): Lang = Lang.fromCode(prefs.getString("lang", null))

    fun save(lang: Lang) {
        prefs.edit().putString("lang", lang.code).apply()
        L.lang = lang
    }

    /** Chamado no início do processo (e antes de qualquer tela). */
    fun apply() { L.lang = load() }
}
