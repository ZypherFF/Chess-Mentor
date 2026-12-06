package dev.chessmentor.core.session

import dev.chessmentor.core.hints.HintLevel
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.i18n.Tr

enum class EngineSource(private val tr: Tr) {
    LOCAL(L.tr("Stockfish on this device", "Stockfish no aparelho", "Stockfish en el dispositivo")),
    REMOTE(L.tr("Remote API (chess-api.com)", "API remota (chess-api.com)", "API remota (chess-api.com)"));

    val label: String get() = tr.get()
}

enum class PlayerSide(private val tr: Tr) {
    AUTO(L.tr("Automatic (bottom pieces)", "Automático (peças de baixo)", "Automático (piezas de abajo)")),
    WHITE(L.tr("White", "Brancas", "Blancas")),
    BLACK(L.tr("Black", "Pretas", "Negras"));

    val label: String get() = tr.get()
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
