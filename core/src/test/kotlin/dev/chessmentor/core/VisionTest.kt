package dev.chessmentor.core

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.tracker.PositionTracker
import dev.chessmentor.core.tracker.TrackResult
import dev.chessmentor.core.vision.BoardLocator
import dev.chessmentor.core.vision.BoardReader
import dev.chessmentor.core.vision.BoardRect
import dev.chessmentor.core.vision.Colors
import dev.chessmentor.core.vision.RgbFrame
import dev.chessmentor.core.vision.ShapeMask
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Desenha uma tela "parecida" com o app: fundo escuro, barras de jogador, tabuleiro verde/creme,
 * coordenadas nos cantos, destaque amarelo do último lance e peças estilizadas
 * (brancas: preenchimento claro com contorno escuro; pretas: preenchimento escuro com brilho claro).
 */
object FakeScreen {
    val LIGHT = Colors.rgb(235, 236, 208)
    val DARK = Colors.rgb(115, 149, 82)
    val HL_LIGHT = Colors.rgb(245, 246, 130)
    val HL_DARK = Colors.rgb(185, 202, 67)
    val BG = Colors.rgb(48, 46, 43)

    fun render(
        pos: Position,
        width: Int = 1080,
        height: Int = 2340,
        board: BoardRect = BoardRect(0, 620, 1080),
        whiteBottom: Boolean = true,
        lastMove: Move? = null,
        arrow: Pair<Int, Int>? = null,
    ): RgbFrame {
        val px = IntArray(width * height) { BG }
        fun fill(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) {
            for (y in maxOf(0, y0) until minOf(height, y1)) for (x in maxOf(0, x0) until minOf(width, x1)) px[y * width + x] = c
        }
        // Barras de jogadores e botões.
        fill(20, board.top - 120, 500, board.top - 30, Colors.rgb(70, 68, 65))
        fill(20, board.bottom + 30, 500, board.bottom + 120, Colors.rgb(70, 68, 65))
        fill(0, height - 200, width, height, Colors.rgb(38, 37, 34))
        val sq = board.size / 8
        for (row in 0 until 8) for (col in 0 until 8) {
            val bsq = if (whiteBottom) Square.of(col, 7 - row) else Square.of(7 - col, row)
            val light = (col + row) % 2 == 0
            val hl = lastMove != null && (bsq == lastMove.from || bsq == lastMove.to)
            val c = when { hl && light -> HL_LIGHT; hl -> HL_DARK; light -> LIGHT; else -> DARK }
            val x0 = board.left + col * sq
            val y0 = board.top + row * sq
            fill(x0, y0, x0 + sq, y0 + sq, c)
            // Coordenadas desenhadas nos cantos (como no app).
            val text = if (light) DARK else LIGHT
            if (col == 0) fill(x0 + 4, y0 + 4, x0 + 18, y0 + 26, text)
            if (row == 7) fill(x0 + sq - 20, y0 + sq - 28, x0 + sq - 6, y0 + sq - 6, text)
            val p = pos[bsq]
            if (p != 0) drawPiece(px, width, x0, y0, sq, white = p > 0, size = abs(p))
        }
        if (arrow != null) {
            // Seta semitransparente do overlay (vermelha), para testar a máscara.
            val (from, to) = arrow
            val (fx, fy) = center(board, from, whiteBottom)
            val (tx, ty) = center(board, to, whiteBottom)
            val steps = 400
            for (i in 0..steps) {
                val x = fx + (tx - fx) * i / steps
                val y = fy + (ty - fy) * i / steps
                fill(x - 9, y - 9, x + 9, y + 9, Colors.rgb(230, 60, 40))
            }
        }
        return RgbFrame(width, height, px)
    }

    fun center(board: BoardRect, sq: Int, whiteBottom: Boolean): Pair<Int, Int> {
        val col = if (whiteBottom) Square.file(sq) else 7 - Square.file(sq)
        val row = if (whiteBottom) 7 - Square.rank(sq) else Square.rank(sq)
        val s = board.size / 8
        return Pair(board.left + col * s + s / 2, board.top + row * s + s / 2)
    }

    private fun drawPiece(px: IntArray, width: Int, x0: Int, y0: Int, sq: Int, white: Boolean, size: Int) {
        val fill = if (white) Colors.rgb(249, 249, 249) else Colors.rgb(86, 83, 82)
        val edge = if (white) Colors.rgb(60, 58, 56) else Colors.rgb(30, 30, 30)
        val shine = Colors.rgb(240, 240, 240)
        val cx = x0 + sq / 2
        val cy = y0 + sq / 2 + sq / 10
        val r = sq * (0.22 + 0.025 * size)
        for (y in y0 until y0 + sq) for (x in x0 until x0 + sq) {
            val dx = (x - cx).toDouble()
            val dy = (y - cy).toDouble() * 0.85
            val d = Math.sqrt(dx * dx + dy * dy)
            val c = when {
                d < r - 6 -> if (!white && dx < -r / 3 && dy < -r / 3) shine else fill
                d < r -> edge
                else -> continue
            }
            px[y * width + x] = c
        }
        // "Cabeça" da peça — chega perto do topo da casa como reis e damas reais.
        val headR = sq * 0.1
        val hy = y0 + sq * 0.2
        for (y in y0 until y0 + sq / 2) for (x in x0 until x0 + sq) {
            val d = Math.hypot((x - cx).toDouble(), y - hy)
            if (d < headR) px[y * width + x] = if (d < headR - 4) fill else edge
        }
    }
}

class VisionTest {
    @Test fun locatesBoardOnPhoneScreen() {
        val rect = BoardRect(0, 620, 1080)
        val frame = FakeScreen.render(Position.start(), board = rect)
        val found = assertNotNull(BoardLocator().locate(frame))
        assertTrue(abs(found.left - rect.left) <= 3 && abs(found.top - rect.top) <= 6 && abs(found.size - rect.size) <= 6, "$found")
    }

    @Test fun locatesSmallerOffsetBoardMidGameWithHighlights() {
        val rect = BoardRect(60, 500, 960)
        val p = Position.start().play(Move.parseUci("e2e4")).play(Move.parseUci("c7c5"))
        val frame = FakeScreen.render(p, board = rect, lastMove = Move.parseUci("c7c5"))
        val found = assertNotNull(BoardLocator().locate(frame))
        assertTrue(abs(found.left - rect.left) <= 3 && abs(found.top - rect.top) <= 6 && abs(found.size - rect.size) <= 6, "$found")
    }

    @Test fun noBoardOnHomeScreen() {
        val frame = RgbFrame(1080, 2340, IntArray(1080 * 2340) { FakeScreen.BG })
        assertEquals(null, BoardLocator().locate(frame))
    }

    @Test fun readsOccupancyInBothOrientations() {
        for (whiteBottom in listOf(true, false)) {
            val rect = BoardRect(0, 620, 1080)
            val reader = BoardReader()
            assertTrue(reader.calibrateFromStart(FakeScreen.render(Position.start(), board = rect, whiteBottom = whiteBottom), rect))
            assertEquals(whiteBottom, reader.whiteAtBottom)
            val p = Position.fromFen("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4")
            val occ = reader.read(FakeScreen.render(p, board = rect, whiteBottom = whiteBottom, lastMove = Move.parseUci("g8f6")), rect)
            assertTrue(occ.contentEquals(p.occupancy()), "orientação brancas embaixo=$whiteBottom")
        }
    }

    @Test fun overlayArrowIsIgnoredThroughMask() {
        val rect = BoardRect(0, 620, 1080)
        val reader = BoardReader()
        reader.calibrateFromStart(FakeScreen.render(Position.start(), board = rect), rect)
        val p = Position.start()
        val e2 = Square.parse("e2"); val e4 = Square.parse("e4")
        val frame = FakeScreen.render(p, board = rect, arrow = e2 to e4)
        val (fx, fy) = FakeScreen.center(rect, e2, true)
        val (tx, ty) = FakeScreen.center(rect, e4, true)
        val mask = ShapeMask(segments = listOf(floatArrayOf(fx.toFloat(), fy.toFloat(), tx.toFloat(), ty.toFloat(), 14f)))
        val occ = reader.read(frame, rect, mask)
        // e3 está vazia, mesmo com a seta passando por cima dela.
        assertEquals(0, occ[Square.parse("e3")])
        assertEquals(0, occ[e4])
    }

    @Test fun endToEndScreenToMoves() {
        val rect = BoardRect(0, 620, 1080)
        val reader = BoardReader()
        val tracker = PositionTracker()
        val screen0 = FakeScreen.render(Position.start(), board = rect, whiteBottom = false)
        val found = assertNotNull(BoardLocator().locate(screen0))
        assertTrue(reader.calibrateFromStart(screen0, found))
        var p = Position.start()
        for (uci in listOf("d2d4", "g8f6", "c2c4", "e7e6", "b1c3", "f8b4", "e2e3", "e8g8")) {
            val m = Move.parseUci(uci)
            p = p.play(m)
            val r = tracker.update(reader.read(FakeScreen.render(p, board = rect, whiteBottom = false, lastMove = m), found))
            assertIs<TrackResult.Moved>(r, "lance $uci")
        }
        assertEquals(p.key(), tracker.position.key())
    }
}
