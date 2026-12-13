package dev.chessmentor.core.review

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Piece
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.chess.San
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.engine.Analysis
import dev.chessmentor.core.engine.Score
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.i18n.Tr
import kotlin.math.exp

/** Categories in the style of Chess.com's game review. */
enum class MoveClass(private val tr: Tr, val symbol: String, val argb: Long) {
    BRILLIANT(L.tr("Brilliant", "Brilhante", "Brillante"), "!!", 0xFF26C2A3),
    GREAT(L.tr("Great", "Ótimo", "Muy buena"), "!", 0xFF5C8BB0),
    BEST(L.tr("Best", "Melhor", "Mejor"), "★", 0xFF81B64C),
    EXCELLENT(L.tr("Excellent", "Excelente", "Excelente"), "👍", 0xFF96BC4B),
    GOOD(L.tr("Good", "Bom", "Buena"), "✓", 0xFF95AF8A),
    BOOK(L.tr("Book", "Teoria", "Teoría"), "📖", 0xFFA88865),
    INACCURACY(L.tr("Inaccuracy", "Imprecisão", "Imprecisión"), "?!", 0xFFF7C631),
    MISTAKE(L.tr("Mistake", "Erro", "Error"), "?", 0xFFFFA459),
    MISS(L.tr("Missed chance", "Chance perdida", "Oportunidad perdida"), "✗", 0xFFFF7769),
    BLUNDER(L.tr("Blunder", "Capivarada", "Error grave"), "??", 0xFFFA412D);

    val label: String get() = tr.get()
}

data class MoveReview(
    val ply: Int,
    val side: Side,
    val move: Move,
    val san: String,
    val classification: MoveClass,
    /** Mover's winning chance (0-100) before the move, assuming the best move. */
    val winBefore: Double,
    /** Mover's winning chance (0-100) after the move played. */
    val winAfter: Double,
    val accuracy: Double,
    val bestMove: Move?,
    val bestSan: String?,
    /** Evaluation after the move, from White's point of view. */
    val evalAfter: Score,
) {
    val winLoss: Double get() = (winBefore - winAfter).coerceAtLeast(0.0)
}

object WinChance {
    /** Lichess formula, fitted on real games. Result is 0-100. */
    fun fromCp(cp: Int): Double {
        val c = cp.coerceIn(-1000, 1000)
        return 50 + 50 * (2 / (1 + exp(-0.00368208 * c)) - 1)
    }

    fun of(score: Score, pov: Side): Double = when (val s = score.forSide(pov)) {
        is Score.Mate -> if (s.moves > 0) 100.0 else 0.0
        is Score.Cp -> fromCp(s.value)
    }

    /** Move accuracy (0-100) from the winning chance lost. Lichess formula. */
    fun moveAccuracy(winLoss: Double): Double =
        (103.1668 * exp(-0.04354 * winLoss.coerceAtLeast(0.0)) - 3.1669).coerceIn(0.0, 100.0)
}

/**
 * Classifies a move from two analyses:
 *  - [before]: the position before the move (ideally MultiPV >= 2);
 *  - [after]: the position after it.
 */
class MoveClassifier(
    private val thresholds: Thresholds = Thresholds(),
    private val book: OpeningBook? = OpeningBook.DEFAULT,
) {
    data class Thresholds(
        val excellent: Double = 2.0,
        val good: Double = 5.0,
        val inaccuracy: Double = 10.0,
        val mistake: Double = 20.0,
        /** "Great": the only good move; the second best loses at least this much. */
        val onlyMoveGap: Double = 15.0,
    )

    fun classify(
        before: Position,
        move: Move,
        analysisBefore: Analysis,
        analysisAfter: Analysis,
        ply: Int = 0,
        history: List<Move> = emptyList(),
    ): MoveReview {
        val side = before.sideToMove
        val after = before.play(move)
        val san = San.of(before, move)
        val bestLine = analysisBefore.best
        val bestMove = analysisBefore.bestMove
        val evalBefore = bestLine?.score ?: Score.Cp(0)
        val evalAfter = when {
            after.isCheckmate() -> Score.Mate(side.sign)
            after.isStalemate() -> Score.Cp(0)
            else -> analysisAfter.best?.score ?: evalBefore
        }
        val winBefore = WinChance.of(evalBefore, side)
        val winAfter = WinChance.of(evalAfter, side)
        val loss = (winBefore - winAfter).coerceAtLeast(0.0)
        val isBest = move == bestMove

        val cls = when {
            book != null && book.contains(history + move) -> MoveClass.BOOK
            (isBest || loss < 0.5) && isBrilliant(before, move, after, winBefore, winAfter) -> MoveClass.BRILLIANT
            isBest && isOnlyMove(analysisBefore, side, winBefore) -> MoveClass.GREAT
            isBest || loss < 0.5 -> MoveClass.BEST
            loss < thresholds.excellent -> MoveClass.EXCELLENT
            loss < thresholds.good -> MoveClass.GOOD
            // Was clearly winning and let it slip, without actually losing.
            winBefore >= 80 && winAfter in 35.0..65.0 && loss >= thresholds.mistake -> MoveClass.MISS
            loss < thresholds.inaccuracy -> MoveClass.INACCURACY
            loss < thresholds.mistake -> MoveClass.MISTAKE
            else -> MoveClass.BLUNDER
        }
        val bestSan = bestMove?.takeIf { before.isLegal(it) }?.let { San.of(before, it) }
        return MoveReview(
            ply, side, move, san, cls, winBefore, winAfter,
            WinChance.moveAccuracy(loss), bestMove, bestSan, evalAfter,
        )
    }

    private fun isOnlyMove(a: Analysis, side: Side, winBest: Double): Boolean {
        val second = a.lines.getOrNull(1) ?: return false
        val winSecond = WinChance.of(second.score, side)
        // Only meaningful if the best move keeps a reasonable position.
        return winBest >= 40 && winBest - winSecond >= thresholds.onlyMoveGap
    }

    /**
     * Brilliant: a (nearly) perfect move that gives up material (the moved piece is attacked and
     * poorly defended, or another is left hanging) while the position stays good.
     * Already won positions and pawn sacrifices are excluded.
     */
    private fun isBrilliant(before: Position, move: Move, after: Position, winBefore: Double, winAfter: Double): Boolean {
        if (winAfter < 50 || winBefore > 97) return false
        val side = before.sideToMove
        val captured = Piece.type(before.capturedBy(move))
        val moved = Piece.type(after[move.to])
        if (moved == Piece.KING) return false
        val movedSacrificed = moved >= Piece.KNIGHT &&
            Hanging.isEnPrise(after, move.to, side) &&
            Piece.value(moved) > Piece.value(captured) + 50
        val otherSacrificed = Hanging.pieces(after, side)
            .filter { it != move.to }
            .any { Piece.type(after[it]) >= Piece.KNIGHT && !Hanging.pieces(before, side).contains(it) }
        return movedSacrificed || otherSacrificed
    }
}

/** Simple hanging-piece detection (no full SEE). */
object Hanging {
    /** Can the opponent capture [owner]'s piece on [sq] with gain? */
    fun isEnPrise(pos: Position, sq: Int, owner: Side): Boolean {
        val piece = pos[sq]
        if (piece == 0) return false
        val attackers = pos.attackers(sq, owner.opposite)
        if (attackers.isEmpty()) return false
        val defenders = pos.attackers(sq, owner)
        val value = Piece.value(Piece.type(piece))
        val cheapest = attackers.minOf { Piece.value(Piece.type(pos[it])) }
        return defenders.isEmpty() || cheapest < value
    }

    /** [owner]'s pieces, except the king, that are en prise. */
    fun pieces(pos: Position, owner: Side): List<Int> =
        (0 until 64).filter { sq ->
            val p = pos[sq]
            p != 0 && Piece.sideOf(p) == owner && Piece.type(p) != Piece.KING && isEnPrise(pos, sq, owner)
        }
}
