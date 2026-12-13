package dev.chessmentor.app

import android.content.Context
import dev.chessmentor.core.style.StyleSettings

/** Stores the chosen style (theme, colors, animations) as the shareable "CM1|..." code. */
class StyleStore(context: Context) {
    private val prefs = context.getSharedPreferences("mentor_style", Context.MODE_PRIVATE)

    fun load(): StyleSettings = prefs.getString("code", null)?.let { StyleSettings.decode(it) } ?: StyleSettings()

    fun save(s: StyleSettings) {
        prefs.edit().putString("code", s.encode()).apply()
    }
}
