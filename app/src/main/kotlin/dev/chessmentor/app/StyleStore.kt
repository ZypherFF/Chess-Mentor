package dev.chessmentor.app

import android.content.Context
import dev.chessmentor.core.style.StyleSettings

/** Guarda o estilo escolhido (tema, cores, animações) como o código compartilhável "CM1|...". */
class StyleStore(context: Context) {
    private val prefs = context.getSharedPreferences("mentor_style", Context.MODE_PRIVATE)

    fun load(): StyleSettings = prefs.getString("code", null)?.let { StyleSettings.decode(it) } ?: StyleSettings()

    fun save(s: StyleSettings) {
        prefs.edit().putString("code", s.encode()).apply()
    }
}
