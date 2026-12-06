package dev.chessmentor.core

import dev.chessmentor.core.chess.Game
import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.chess.San
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChessRulesTest {
    private fun perft(p: Position, depth: Int): Long {
        if (depth == 0) return 1
        val moves = p.legalMoves()
        if (depth == 1) return moves.size.toLong()
        return moves.sumOf { perft(p.play(it), depth - 1) }
    }

    // Valores de referência: https://www.chessprogramming.org/Perft_Results
    @Test fun perftStart() = assertEquals(197_281, perft(Position.start(), 4))

    @Test fun perftKiwipete() = assertEquals(
        97_862,
        perft(Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"), 3),
    )

    @Test fun perftPosition3() = assertEquals(43_238, perft(Position.fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1"), 4))

    @Test fun perftPosition4() = assertEquals(
        9_467,
        perft(Position.fromFen("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1"), 3),
    )

    @Test fun perftPosition5() = assertEquals(
        62_379,
        perft(Position.fromFen("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8"), 3),
    )

    @Test fun fenRoundTrip() {
        val fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        assertEquals(fen, Position.fromFen(fen).toFen())
    }

    @Test fun sanAndPgn() {
        val g = Game()
        for (s in listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "Ng5", "d5", "exd5", "Nxd5", "Nxf7", "Kxf7", "Qf3+")) {
            g.play(San.parse(g.current, s))
        }
        assertEquals("Qf3+", g.sanMoves().last())
        val pgn = g.toPgn()
        assertTrue(pgn.contains("1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. Ng5 d5 5. exd5 Nxd5 6. Nxf7 Kxf7 7. Qf3+ *"), pgn)
    }

    @Test fun sanDisambiguationCastlingPromotionMate() {
        val p = Position.fromFen("1k6/6P1/8/8/8/8/8/R3K2R w KQ - 0 1")
        assertEquals("O-O", San.of(p, Move.parseUci("e1g1")))
        assertEquals("O-O-O", San.of(p, Move.parseUci("e1c1")))
        assertEquals("g8=Q+", San.of(p, Move.parseUci("g7g8q")))
        val rooks = Position.fromFen("1k6/8/8/8/8/8/4K3/R6R w - - 0 1")
        assertEquals("Rad1", San.of(rooks, Move.parseUci("a1d1")))
        val files = Position.fromFen("1k6/8/8/R7/8/8/4K3/R7 w - - 0 1")
        assertEquals("R1a3", San.of(files, Move.parseUci("a1a3")))
        val mate = Position.fromFen("6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1")
        assertEquals("Ra8#", San.of(mate, Move.parseUci("a1a8")))
    }
}
