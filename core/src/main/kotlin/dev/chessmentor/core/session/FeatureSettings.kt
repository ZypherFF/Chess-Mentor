package dev.chessmentor.core.session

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
