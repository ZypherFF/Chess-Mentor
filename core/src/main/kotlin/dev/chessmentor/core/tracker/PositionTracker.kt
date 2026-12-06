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

    /**
     * [highlight]: casas com o destaque do último lance que o app desenha (origem e destino).
     * Quando há exatamente 2, viram uma prova forte: o último lance da partida rastreada
     * tem que bater com elas. Isso detecta lances feitos embaixo da seta do overlay e
     * impede que o rastreador "invente" um lance e erre de quem é a vez.
     */
    fun update(observed: IntArray, highlight: Set<Int>? = null, maxDepth: Int = 2): TrackResult {
        require(observed.size == 64)
        val hl = highlight?.takeIf { it.size == 2 }
        val fullyVisible = observed.none { it == Occ.UNKNOWN || it == Occ.OCCUPIED }
        val matching = hypotheses.filter { matches(observed, it.current) }
        val consistent = matching.filter { lastMoveMatches(it, hl) }
        if (consistent.isNotEmpty()) {
            hypotheses = consistent
            return TrackResult.Unchanged
        }
        if (fullyVisible && matches(observed, Position.start()) && game.moves.isNotEmpty()) {
            reset()
            return TrackResult.NewGame
        }
        for (depth in 1..maxDepth) {
            val next = extend(depth, observed)
            if (next.isEmpty()) continue
            val withHl = next.filter { lastMoveMatches(it, hl) }
            // Sem casas encobertas a ocupação já é confiável; com casas encobertas exigimos o destaque.
            val chosen = when {
                withHl.isNotEmpty() -> withHl
                hl == null || fullyVisible -> next
                else -> emptyList()
            }
            if (chosen.isEmpty()) continue
            hypotheses = chosen
            return TrackResult.Moved(chosen.first().moves.takeLast(depth))
        }
        // A ocupação bate mas o destaque não (ex.: casa selecionada pelo toque): nada mudou de fato.
        if (matching.isNotEmpty()) {
            hypotheses = matching
            return TrackResult.Unchanged
        }
        return TrackResult.Unexplained
    }

    private fun lastMoveMatches(g: Game, hl: Set<Int>?): Boolean {
        if (hl == null) return true
        val m = g.moves.lastOrNull() ?: return false
        if (setOf(m.from, m.to) == hl) return true
        // Roque: alguns temas destacam rei e torre.
        val before = g.positions[g.positions.size - 2]
        if (Piece.type(before[m.from]) == Piece.KING && kotlin.math.abs(m.to - m.from) == 2) {
            val rookFrom = if (m.to > m.from) m.from + 3 else m.from - 4
            return hl == setOf(m.from, rookFrom)
        }
        return false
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
            // (UNKNOWN casa com qualquer coisa)
            for (sq in 0 until 64) {
                val o = observed[sq]
                if (o == Occ.UNKNOWN) continue
                if (o == Occ.OCCUPIED) { if (pos[sq] == 0) return false else continue }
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
    private var last: String? = null
    private var count = 0

    fun offer(observed: IntArray): IntArray? = offer(observed, observed.joinToString(","))

    /** Versão genérica: [key] identifica a observação. */
    fun <T> offer(value: T, key: String): T? {
        if (last == key) count++ else { last = key; count = 1 }
        return if (count == required) value else null
    }

    fun reset() { last = null; count = 0 }
}
