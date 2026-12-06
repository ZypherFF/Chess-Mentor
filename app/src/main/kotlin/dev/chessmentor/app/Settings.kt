package dev.chessmentor.app

import android.content.Context
import dev.chessmentor.core.hints.HintLevel

enum class EngineSource(val label: String) {
    LOCAL("Stockfish no aparelho"),
    REMOTE("API remota (chess-api.com)"),
}

enum class PlayerSide(val label: String) {
    AUTO("Automático (peças de baixo)"),
    WHITE("Brancas"),
    BLACK("Pretas"),
}

/** Todas as opções que o jogador liga/desliga na gaveta do overlay. */
data class FeatureSettings(
    val hintLevel: HintLevel = HintLevel.FULL,
    val evalBar: Boolean = true,
    val arrows: Int = 1,
    val threatAlerts: Boolean = true,
    val classifyMoves: Boolean = true,
    val classifyOpponent: Boolean = false,
    val coachMessages: Boolean = true,
    val engineSource: EngineSource = EngineSource.LOCAL,
    val thinkTimeMs: Int = 1000,
    val threads: Int = 2,
    val playerSide: PlayerSide = PlayerSide.AUTO,
    val captureFps: Int = 3,
) {
    /** MultiPV: pelo menos 2 para detectar "lance único" (classificação Ótimo). */
    val multiPv: Int get() = maxOf(arrows, 2)
}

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
