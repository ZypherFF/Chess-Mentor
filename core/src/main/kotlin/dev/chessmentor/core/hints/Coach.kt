package dev.chessmentor.core.hints

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Piece
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.chess.San
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.engine.Analysis
import dev.chessmentor.core.review.Hanging
import dev.chessmentor.core.review.WinChance

/** Quanto o overlay revela. Cada nível inclui os anteriores. */
enum class HintLevel(val label: String) {
    OFF("Desligado"),
    EVAL_ONLY("Só avaliação"),
    THREATS("Avaliação + ameaças"),
    PIECE("Qual peça mover"),
    FULL("Lance completo"),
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
            message = "Atenção: ${danger.joinToString { describe(pos, it) }} sob ataque"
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
            if (gap >= 15) return "Só existe um lance bom aqui — calcule com cuidado!"
        }
        val bm = a.bestMove
        if (bm != null && pos.isLegal(bm)) {
            val captured = pos.capturedBy(bm)
            if (captured != 0 && Hanging.isEnPrise(pos, bm.to, player.opposite)) return "Há material de graça no tabuleiro."
            if (pos.play(bm).isCheckmate()) return "Existe mate em 1!"
        }
        return when {
            win >= 90 -> "Posição ganha: simplifique e converta."
            win <= 10 -> "Posição difícil: procure complicações."
            else -> null
        }
    }

    fun describe(pos: Position, sq: Int): String {
        val name = when (Piece.type(pos[sq])) {
            Piece.PAWN -> "peão"; Piece.KNIGHT -> "cavalo"; Piece.BISHOP -> "bispo"
            Piece.ROOK -> "torre"; Piece.QUEEN -> "dama"; Piece.KING -> "rei"; else -> "?"
        }
        return "$name em ${Square.name(sq)}"
    }

    fun moveText(pos: Position, move: Move?): String? = move?.takeIf { pos.isLegal(it) }?.let { San.of(pos, it) }
}
