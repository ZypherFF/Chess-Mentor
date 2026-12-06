package dev.chessmentor.core.tracker

import dev.chessmentor.core.chess.Game
import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Piece
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.vision.Occ

sealed class TrackResult {
    data object Unchanged : TrackResult()
    data object NewGame : TrackResult()
    data class Moved(val moves: List<Move>) : TrackResult()
    /** A tela mudou de um jeito que nenhum lance legal explica (animação, arrasto, menu...). */
    data object Unexplained : TrackResult()
}

/**
 * Mantém a partida a partir do que a visão enxerga.
 *
 * A visão só precisa dizer "vazia / peça branca / peça preta" por casa: o tipo de cada
 * peça vem da própria partida, porque procuramos o lance legal (ou par de lances, se o
 * bot respondeu entre dois quadros) que leva à ocupação observada.
 *
 * Ambiguidades (ex.: promoção a dama ou a cavalo têm a mesma ocupação) viram hipóteses
 * paralelas; lances seguintes que só uma delas explica eliminam as outras.
 */
class PositionTracker(private val maxHypotheses: Int = 8) {
    private var hypotheses: List<Game> = listOf(Game())

    /** Hipótese principal (prefere promoção a dama). */
    val game: Game get() = hypotheses.first()
    val position: Position get() = game.current
    val ambiguous: Boolean get() = hypotheses.size > 1

    fun reset(start: Position = Position.start()) {
        hypotheses = listOf(Game(start))
    }

    fun update(observed: IntArray): TrackResult {
        require(observed.size == 64)
        if (hypotheses.any { matches(observed, it.current) }) {
            hypotheses = hypotheses.filter { matches(observed, it.current) }
            return TrackResult.Unchanged
        }
        if (observed.none { it == Occ.UNKNOWN } && matches(observed, Position.start()) && game.moves.isNotEmpty()) {
            reset()
            return TrackResult.NewGame
        }
        for (depth in 1..2) {
            val next = extend(depth, observed)
            if (next.isNotEmpty()) {
                val primary = next.first()
                hypotheses = next
                return TrackResult.Moved(primary.moves.takeLast(depth))
            }
        }
        return TrackResult.Unexplained
    }

    private fun extend(depth: Int, observed: IntArray): List<Game> {
        val found = LinkedHashMap<String, Game>()
        for (h in hypotheses) {
            for (seq in sequences(h.current, depth)) {
                var p = h.current
                for (m in seq) p = p.play(m)
                if (!matches(observed, p)) continue
                val g = Game(h.initial)
                for (m in h.moves) g.play(m)
                for (m in seq) g.play(m)
                found.putIfAbsent(p.key() + "|" + g.moves.joinToString(), g)
            }
        }
        return found.values
            .sortedBy { g -> g.moves.sumOf { promotionPenalty(it) } }
            .distinctBy { it.current.key() + it.moves.size }
            .take(maxHypotheses)
    }

    private fun sequences(p: Position, depth: Int): Sequence<List<Move>> = sequence {
        val legal = p.legalMoves()
        if (depth == 1) legal.forEach { yield(listOf(it)) }
        else for (m in legal) {
            val p1 = p.play(m)
            for (m2 in p1.legalMoves()) yield(listOf(m, m2))
        }
    }

    private fun promotionPenalty(m: Move): Int = when (m.promotion) {
        0, Piece.QUEEN -> 0
        Piece.KNIGHT -> 1
        Piece.ROOK -> 2
        else -> 3
    }

    companion object {
        fun matches(observed: IntArray, pos: Position): Boolean {
            for (sq in 0 until 64) {
                val o = observed[sq]
                if (o == Occ.UNKNOWN) continue
                if (o != Integer.signum(pos[sq])) return false
            }
            return true
        }
    }
}

/**
 * Só repassa uma observação depois que ela se repete [required] vezes seguidas —
 * filtra quadros de animação e peças sendo arrastadas.
 */
class Stabilizer(private val required: Int = 2) {
    private var last: IntArray? = null
    private var count = 0

    fun offer(observed: IntArray): IntArray? {
        if (last?.contentEquals(observed) == true) count++ else { last = observed.copyOf(); count = 1 }
        return if (count == required) observed else null
    }

    fun reset() { last = null; count = 0 }
}
