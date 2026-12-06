package dev.chessmentor.core

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.engine.Analysis
import dev.chessmentor.core.engine.PvLine
import dev.chessmentor.core.engine.Score
import dev.chessmentor.core.hints.Coach
import dev.chessmentor.core.hints.HintLevel
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.review.GameReview
import dev.chessmentor.core.review.MoveClass
import dev.chessmentor.core.review.MoveClassifier
import dev.chessmentor.core.review.WinChance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReviewTest {
    private fun analysis(fen: String, vararg lines: Pair<String, Int>) = Analysis(
        fen, 20,
        lines.mapIndexed { i, (m, cp) -> PvLine(i + 1, 20, Score.Cp(cp), listOf(Move.parseUci(m))) },
        lines.firstOrNull()?.let { Move.parseUci(it.first) }, true,
    )

    private val classifier = MoveClassifier(book = null)

    @Test fun winChanceIsSymmetric() {
        assertEquals(50.0, WinChance.fromCp(0), 1e-9)
        assertEquals(100.0, WinChance.fromCp(300) + WinChance.fromCp(-300), 1e-9)
        assertTrue(WinChance.moveAccuracy(0.0) > 99.9)
        assertTrue(WinChance.moveAccuracy(30.0) < 30)
    }

    @Test fun bestMoveAndBlunder() {
        val p = Position.fromFen("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3")
        val before = analysis(p.toFen(), "f1b5" to 30, "d2d4" to 25)
        val best = classifier.classify(p, Move.parseUci("f1b5"), before, analysis("x", "a7a6" to 30))
        assertEquals(MoveClass.BEST, best.classification)

        // Rainha pendurada: avaliação despenca para -700.
        val blunder = classifier.classify(p, Move.parseUci("d1e2"), before, analysis("x", "c6d4" to -700))
        assertEquals(MoveClass.BLUNDER, blunder.classification)
        assertEquals("Bb5", blunder.bestSan)

        val small = classifier.classify(p, Move.parseUci("b1c3"), before, analysis("x", "g8f6" to 5))
        assertEquals(MoveClass.GOOD, small.classification)
    }

    @Test fun brilliantSacrifice() {
        // Bxh7+ "grego": o bispo fica atacado pelo rei sem defesa, mas é o melhor lance e ganha.
        val p = Position.fromFen("r1bq1rk1/pppn1ppp/4p3/3pP3/1b1P4/2NB1N2/PPP2PPP/R2QK2R w KQ - 0 8")
        val m = Move.parseUci("d3h7")
        val before = analysis(p.toFen(), "d3h7" to 250, "e1g1" to 40)
        val after = analysis(p.play(m).toFen(), "g8h7" to 260)
        assertEquals(MoveClass.BRILLIANT, classifier.classify(p, m, before, after).classification)
    }

    @Test fun onlyMoveIsGreat() {
        val p = Position.start()
        val before = analysis(p.toFen(), "e2e4" to 30, "d2d4" to -400)
        assertEquals(MoveClass.GREAT, classifier.classify(p, Move.parseUci("e2e4"), before, analysis("x", "e7e5" to 30)).classification)
    }

    @Test fun bookAndAccuracySummary() {
        val bookClassifier = MoveClassifier()
        val p = Position.start()
        val r = bookClassifier.classify(p, Move.parseUci("e2e4"), analysis(p.toFen(), "e2e4" to 30), analysis("x", "e7e5" to 30))
        assertEquals(MoveClass.BOOK, r.classification)
        val review = GameReview()
        review.add(r)
        val s = review.summary()
        assertTrue(s.accuracyWhite > 99)
        assertEquals(1, s.countsWhite[MoveClass.BOOK])
    }

    @Test fun coachFlagsHangingPieceAndArrows() {
        // Dama branca em d4 atacada pelo cavalo em c6? Não: cavalo em e6 ataca d4 e a dama está sem defesa.
        val p = Position.fromFen("rnb1kb1r/pppp1ppp/4n3/8/3Q4/8/PPP2PPP/RNB1KBNR w KQkq - 0 5")
        val a = analysis(p.toFen(), "d4e5" to 50, "d4a4" to 40)
        val advice = Coach.advise(p, Side.WHITE, a, HintLevel.FULL, maxArrows = 2, threatAlerts = true)
        assertEquals(listOf(Square.parse("d4")), advice.danger)
        assertEquals(2, advice.arrows.size)
        val off = Coach.advise(p, Side.WHITE, a, HintLevel.EVAL_ONLY, 2, true)
        assertTrue(off.arrows.isEmpty() && off.danger.isEmpty())
    }
}
