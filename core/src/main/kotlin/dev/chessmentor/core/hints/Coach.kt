package dev.chessmentor.core.hints

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Piece
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.chess.San
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.engine.Analysis
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.review.Hanging
import dev.chessmentor.core.review.WinChance

/** Quanto o overlay revela. Cada nível inclui os anteriores. */
enum class HintLevel(private val en: String, private val pt: String, private val es: String) {
    OFF("Off", "Desligado", "Apagado"),
    EVAL_ONLY("Evaluation only", "Só avaliação", "Solo evaluación"),
    THREATS("Evaluation + threats", "Avaliação + ameaças", "Evaluación + amenazas"),
    PIECE("Which piece to move", "Qual peça mover", "Qué pieza mover"),
    FULL("Full move", "Lance completo", "Jugada completa");

    val label: String get() = L.t(en, pt, es)
}

/** O que o overlay deve desenhar para a posição atual. */
data class Advice(
    val arrows: List<Arrow>,
    /** Casas a destacar (peça a mover, no nível PIECE). */
    val highlights: List<Int>,
    /** Peças do jogador que estão penduradas (alerta vermelho). */
    val danger: List<Int>,
    /** Peças do adversário que podem ser capturadas com ganho (alerta verde). */
    val opportunities: List<Int>,
    val message: String?,
)

data class Arrow(val from: Int, val to: Int, val rank: Int, val label: String? = null)

object Coach {
    /**
     * Monta a dica para [pos] do ponto de vista de [player].
     * [analysis] pode ser nula (engine ainda calculando).
     */
    fun advise(
        pos: Position,
        player: Side,
        analysis: Analysis?,
        level: HintLevel,
        maxArrows: Int,
        threatAlerts: Boolean,
    ): Advice {
        if (level == HintLevel.OFF) return Advice(emptyList(), emptyList(), emptyList(), emptyList(), null)
        val ourTurn = pos.sideToMove == player
        val danger = if (threatAlerts && level >= HintLevel.THREATS) dangerFor(pos, player) else emptyList()
        val opps = if (threatAlerts && level >= HintLevel.THREATS && ourTurn) Hanging.pieces(pos, player.opposite) else emptyList()

        val arrows = mutableListOf<Arrow>()
        val highlights = mutableListOf<Int>()
        var message: String? = null
        if (ourTurn && analysis != null) {
            when (level) {
                HintLevel.PIECE -> analysis.bestMove?.let { highlights += it.from }
                HintLevel.FULL -> analysis.lines.take(maxArrows).forEachIndexed { i, line ->
                    val m = line.bestMove ?: return@forEachIndexed
                    arrows += Arrow(m.from, m.to, i, line.score.forSide(player).display())
                }
                else -> {}
            }
            if (level >= HintLevel.THREATS) message = situation(pos, player, analysis)
        }
        if (message == null && danger.isNotEmpty()) {
            message = L.t("Careful: ${danger.joinToString { describe(pos, it) }} under attack", "Atenção: ${danger.joinToString { describe(pos, it) }} sob ataque", "Atención: ${danger.joinToString { describe(pos, it) }} bajo ataque")
        }
        return Advice(arrows, highlights, danger, opps, message)
    }

    /**
     * Peças do jogador em perigo. Na vez do adversário (logo depois do nosso lance),
     * é o que acabamos de deixar pendurado — o alerta de "capivarada".
     */
    fun dangerFor(pos: Position, player: Side): List<Int> = Hanging.pieces(pos, player)

    private fun situation(pos: Position, player: Side, a: Analysis): String? {
        val best = a.best ?: return null
        val win = WinChance.of(best.score, player)
        val second = a.lines.getOrNull(1)
        if (second != null) {
            val gap = win - WinChance.of(second.score, player)
            if (gap >= 15) return L.t("Only one good move here — calculate carefully!", "Só existe um lance bom aqui — calcule com cuidado!", "Solo hay una buena jugada — ¡calcula con cuidado!")
        }
        val bm = a.bestMove
        if (bm != null && pos.isLegal(bm)) {
            val captured = pos.capturedBy(bm)
            if (captured != 0 && Hanging.isEnPrise(pos, bm.to, player.opposite)) return L.t("There is free material on the board.", "Há material de graça no tabuleiro.", "Hay material gratis en el tablero.")
            if (pos.play(bm).isCheckmate()) return L.t("Mate in 1 is available!", "Existe mate em 1!", "¡Hay mate en 1!")
        }
        return when {
            win >= 90 -> L.t("Winning position: simplify and convert.", "Posição ganha: simplifique e converta.", "Posición ganadora: simplifica y convierte.")
            win <= 10 -> L.t("Tough position: look for complications.", "Posição difícil: procure complicações.", "Posición difícil: busca complicaciones.")
            else -> null
        }
    }

    fun describe(pos: Position, sq: Int): String {
        val name = when (Piece.type(pos[sq])) {
            Piece.PAWN -> L.t("pawn", "peão", "peón")
            Piece.KNIGHT -> L.t("knight", "cavalo", "caballo")
            Piece.BISHOP -> L.t("bishop", "bispo", "alfil")
            Piece.ROOK -> L.t("rook", "torre", "torre")
            Piece.QUEEN -> L.t("queen", "dama", "dama")
            Piece.KING -> L.t("king", "rei", "rey")
            else -> "?"
        }
        return "$name ${L.t("on", "em", "en")} ${Square.name(sq)}"
    }

    fun moveText(pos: Position, move: Move?): String? = move?.takeIf { pos.isLegal(it) }?.let { San.of(pos, it) }
}
