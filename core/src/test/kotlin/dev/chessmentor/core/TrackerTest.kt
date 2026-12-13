package dev.chessmentor.core

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Piece
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.tracker.PositionTracker
import dev.chessmentor.core.tracker.Stabilizer
import dev.chessmentor.core.tracker.TrackResult
import dev.chessmentor.core.vision.Occ
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TrackerTest {
    private fun occ(p: Position) = p.occupancy()
    private fun Position.after(vararg uci: String) = uci.fold(this) { p, m -> p.play(Move.parseUci(m)) }

    @Test fun followsSingleMovesAndPairs() {
        val t = PositionTracker()
        val start = Position.start()
        assertEquals(TrackResult.Unchanged, t.update(occ(start)))
        val r1 = t.update(occ(start.after("e2e4")))
        assertEquals(TrackResult.Moved(listOf(Move.parseUci("e2e4"))), r1)
        // Our move and the bot's reply between two frames:
        val r2 = t.update(occ(start.after("e2e4", "e7e5", "g1f3")))
        assertIs<TrackResult.Moved>(r2)
        // Piece types are deduced: f3 holds a KNIGHT even though vision only sees "white piece".
        assertEquals(Piece.KNIGHT, t.position[Square.parse("f3")])
    }

    @Test fun castlingAndEnPassant() {
        val t = PositionTracker()
        val moves = listOf("e2e4", "g8f6", "e4e5", "d7d5", "e5d6", "e7d6", "g1f3", "f8e7", "f1c4", "e8g8", "e1g1")
        var p = Position.start()
        for (m in moves) {
            p = p.play(Move.parseUci(m))
            assertIs<TrackResult.Moved>(t.update(occ(p)), "falhou em $m")
        }
        assertEquals(p.key(), t.position.key())
    }

    @Test fun unknownSquaresAreWildcards() {
        val t = PositionTracker()
        val observed = occ(Position.start().after("d2d4"))
        observed[Square.parse("h8")] = Occ.UNKNOWN
        assertIs<TrackResult.Moved>(t.update(observed))
    }

    @Test fun promotionAmbiguityResolvedLater() {
        val start = Position.fromFen("8/1P4k1/8/8/8/8/6K1/8 w - - 0 1")
        val t = PositionTracker()
        t.reset(start)
        // Knight underpromotion: same occupancy as a queen, so several hypotheses remain.
        val afterPromo = start.after("b7b8n", "g7g6")
        assertIs<TrackResult.Moved>(t.update(occ(afterPromo)))
        assertTrue(t.ambiguous)
        // Only one knight can go from b8 to c6:
        val r = t.update(occ(afterPromo.after("b8c6")))
        assertIs<TrackResult.Moved>(r)
        assertEquals(Piece.KNIGHT, t.position[Square.parse("c6")])
    }

    @Test fun detectsNewGameAndIgnoresNoise() {
        val t = PositionTracker()
        t.update(occ(Position.start().after("e2e4")))
        val noise = occ(Position.start())
        noise[Square.parse("e4")] = Occ.BLACK
        assertEquals(TrackResult.Unexplained, t.update(noise))
        assertEquals(TrackResult.NewGame, t.update(occ(Position.start())))
    }

    @Test fun stabilizerNeedsRepeats() {
        val s = Stabilizer(2)
        val a = occ(Position.start())
        assertEquals(null, s.offer(a))
        assertTrue(s.offer(a) != null)
        assertEquals(null, s.offer(a))
    }
}
