package dev.chessmentor.core

import dev.chessmentor.core.chess.Game
import dev.chessmentor.core.chess.San
import dev.chessmentor.core.engine.Score
import dev.chessmentor.core.engine.SearchLimit
import dev.chessmentor.core.engine.UciEngine
import dev.chessmentor.core.review.GameReview
import dev.chessmentor.core.review.MoveClass
import dev.chessmentor.core.review.MoveClassifier
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Roda só se houver um Stockfish instalado (STOCKFISH_PATH ou /usr/games/stockfish). */
class StockfishIntegrationTest {
    private val binary = File(System.getenv("STOCKFISH_PATH") ?: "/usr/games/stockfish")

    @Test fun findsMateAndReviewsScholarsMate() {
        assumeTrue(binary.canExecute(), "Stockfish não encontrado")
        UciEngine.launch(binary, mapOf("Threads" to 2, "Hash" to 64)).use { engine ->
            assertTrue(engine.name.startsWith("Stockfish"), engine.name)
            val mateIn1 = engine.analyze("r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5Q2/PPPP1PPP/RNB1K1NR w KQkq - 4 4", SearchLimit.Depth(12), 2)
            assertEquals("f3f7", mateIn1.bestMove?.uci())
            assertEquals(Score.Mate(1), mateIn1.best?.score)

            // Revisão completa do mate do pastor: 3...Nf6?? deve sair como capivarada.
            val game = Game()
            val review = GameReview()
            val classifier = MoveClassifier()
            var before = engine.analyze(game.current.toFen(), SearchLimit.Depth(12), 2)
            for (san in listOf("e4", "e5", "Bc4", "Nc6", "Qh5", "Nf6", "Qxf7#")) {
                val pos = game.current
                val move = San.parse(pos, san)
                game.play(move)
                val after = if (game.current.isCheckmate()) before.copy(lines = emptyList())
                else engine.analyze(game.current.toFen(), SearchLimit.Depth(12), 2)
                review.add(classifier.classify(pos, move, before, after, game.moves.size, game.moves.dropLast(1)))
                before = after
            }
            val byMove = review.moves.associate { it.san to it.classification }
            assertEquals(MoveClass.BLUNDER, byMove["Nf6"])
            assertTrue(byMove["Qxf7#"] in setOf(MoveClass.BEST, MoveClass.GREAT))
            val s = review.summary()
            assertTrue(s.accuracyWhite > s.accuracyBlack, "$s")
        }
    }
}
