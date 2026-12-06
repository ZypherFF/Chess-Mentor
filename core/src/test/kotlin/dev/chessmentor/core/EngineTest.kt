package dev.chessmentor.core

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.engine.Score
import dev.chessmentor.core.engine.SearchLimit
import dev.chessmentor.core.engine.UciEngine
import dev.chessmentor.core.engine.UciParser
import java.io.PipedInputStream
import java.io.PipedOutputStream
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EngineTest {
    @Test fun parsesInfoLine() {
        val i = UciParser.parseInfo("info depth 20 seldepth 28 multipv 2 score cp -34 nodes 1000 nps 5 pv e7e5 g1f3 b8c6")!!
        assertEquals(20, i.depth)
        assertEquals(2, i.multipv)
        assertEquals(Score.Cp(-34), i.score)
        assertEquals(listOf("e7e5", "g1f3", "b8c6"), i.pv.map { it.uci() })
        assertEquals(Score.Mate(-3), UciParser.parseInfo("info depth 9 score mate -3 pv a1a2")!!.score)
        assertEquals(null, UciParser.parseInfo("info string NNUE evaluation enabled"))
        assertEquals(Move.parseUci("e2e4"), UciParser.parseBestMove("bestmove e2e4 ponder e7e5"))
    }

    /** Engine falsa que responde como o Stockfish, para testar o protocolo sem binário. */
    private fun fakeEngine(): UciEngine {
        val toEngine = PipedInputStream()
        val fromUs = PipedOutputStream(toEngine)
        val fromEngine = PipedInputStream()
        val engineOut = PipedOutputStream(fromEngine)
        thread(isDaemon = true) {
            val w = engineOut.bufferedWriter()
            fun say(s: String) { w.write(s); w.newLine(); w.flush() }
            toEngine.bufferedReader().forEachLine { cmd ->
                when {
                    cmd == "uci" -> { say("id name FakeFish 1.0"); say("uciok") }
                    cmd == "isready" -> say("readyok")
                    cmd.startsWith("go") -> {
                        say("info depth 1 multipv 1 score cp 20 pv e7e5")
                        say("info depth 1 multipv 2 score cp 10 pv c7c5")
                        say("info depth 2 multipv 1 score cp 30 pv e7e5 g1f3")
                        say("info depth 2 multipv 2 score cp -50 pv c7c5 g1f3")
                        say("bestmove e7e5 ponder g1f3")
                    }
                }
            }
        }
        return UciEngine(fromEngine, fromUs)
    }

    @Test fun analyzesWithMultiPvAndNormalizesScoresToWhite() {
        val engine = fakeEngine()
        assertEquals("FakeFish 1.0", engine.name)
        val updates = mutableListOf<Int>()
        // Pretas jogam: +30 para quem joga = -30 do ponto de vista das brancas.
        val a = engine.analyze(
            "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1",
            SearchLimit.Depth(2), multiPv = 2,
        ) { updates += it.depth }
        assertEquals(Move.parseUci("e7e5"), a.bestMove)
        assertEquals(2, a.depth)
        assertEquals(Score.Cp(-30), a.lines[0].score)
        assertEquals(Score.Cp(50), a.lines[1].score)
        assertTrue(updates.isNotEmpty())
    }
}
