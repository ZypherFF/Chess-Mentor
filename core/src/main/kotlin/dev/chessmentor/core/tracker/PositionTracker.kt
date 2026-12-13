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
    /** The screen changed in a way no legal move explains (animation, drag, menu...). */
    data object Unexplained : TrackResult()
}

/**
 * Keeps the game from what the vision code sees.
 *
 * Vision only reports "empty / white piece / black piece" per square; piece types come from
 * the game itself, by finding the legal move (or pair of moves, if the bot replied between
 * frames) that produces the observed occupancy.
 *
 * Ambiguities (queen and knight promotions look the same) become parallel hypotheses,
 * which later moves eliminate.
 */
class PositionTracker(private val maxHypotheses: Int = 8) {
    private var hypotheses: List<Game> = listOf(Game())

    /** Main hypothesis (prefers queen promotion). */
    val game: Game get() = hypotheses.first()
    val position: Position get() = game.current
    val ambiguous: Boolean get() = hypotheses.size > 1

    fun reset(start: Position = Position.start()) {
        hypotheses = listOf(Game(start))
    }

    /**
     * [highlight]: the last-move squares highlighted by the app. When there are exactly 2, the
     * last tracked move must match them. This detects moves made under an overlay arrow and
     * keeps the tracker from inventing a move and getting the turn wrong.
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
            // With no covered squares occupancy is reliable; otherwise require the highlight.
            val chosen = when {
                withHl.isNotEmpty() -> withHl
                hl == null || fullyVisible -> next
                else -> emptyList()
            }
            if (chosen.isEmpty()) continue
            hypotheses = chosen
            return TrackResult.Moved(chosen.first().moves.takeLast(depth))
        }
        // Occupancy matches but the highlight does not (e.g. a tapped square): nothing changed.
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
        // Castling: some themes highlight the king and the rook.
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
            // (UNKNOWN matches anything)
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
 * Forwards an observation only after [required] identical repeats, which filters out
 * animation frames and dragged pieces.
 */
class Stabilizer(private val required: Int = 2) {
    private var last: String? = null
    private var count = 0

    fun offer(observed: IntArray): IntArray? = offer(observed, observed.joinToString(","))

    /** Generic version: [key] identifies the observation. */
    fun <T> offer(value: T, key: String): T? {
        if (last == key) count++ else { last = key; count = 1 }
        return if (count == required) value else null
    }

    fun reset() { last = null; count = 0 }
}
