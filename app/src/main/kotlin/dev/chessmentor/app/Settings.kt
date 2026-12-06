package dev.chessmentor.app

import android.content.Context
import dev.chessmentor.core.hints.HintLevel
import dev.chessmentor.core.session.EngineSource
import dev.chessmentor.core.session.FeatureSettings
import dev.chessmentor.core.session.PlayerSide

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("mentor", Context.MODE_PRIVATE)

    fun load(): FeatureSettings {
        val d = FeatureSettings()
        return FeatureSettings(
            hintLevel = enumOr(prefs.getString("hintLevel", null), d.hintLevel),
            evalBar = prefs.getBoolean("evalBar", d.evalBar),
            arrows = prefs.getInt("arrows", d.arrows),
            threatAlerts = prefs.getBoolean("threatAlerts", d.threatAlerts),
            classifyMoves = prefs.getBoolean("classifyMoves", d.classifyMoves),
            classifyOpponent = prefs.getBoolean("classifyOpponent", d.classifyOpponent),
            coachMessages = prefs.getBoolean("coachMessages", d.coachMessages),
            engineSource = enumOr(prefs.getString("engineSource", null), d.engineSource),
            thinkTimeMs = prefs.getInt("thinkTimeMs", d.thinkTimeMs),
            threads = prefs.getInt("threads", d.threads),
            playerSide = enumOr(prefs.getString("playerSide", null), d.playerSide),
            captureFps = prefs.getInt("captureFps", d.captureFps),
        )
    }

    fun save(s: FeatureSettings) {
        prefs.edit()
            .putString("hintLevel", s.hintLevel.name)
            .putBoolean("evalBar", s.evalBar)
            .putInt("arrows", s.arrows)
            .putBoolean("threatAlerts", s.threatAlerts)
            .putBoolean("classifyMoves", s.classifyMoves)
            .putBoolean("classifyOpponent", s.classifyOpponent)
            .putBoolean("coachMessages", s.coachMessages)
            .putString("engineSource", s.engineSource.name)
            .putInt("thinkTimeMs", s.thinkTimeMs)
            .putInt("threads", s.threads)
            .putString("playerSide", s.playerSide.name)
            .putInt("captureFps", s.captureFps)
            .apply()
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
}
