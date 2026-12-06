package dev.chessmentor.core

import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.vision.BoardLocator
import dev.chessmentor.core.vision.BoardReader
import dev.chessmentor.core.vision.RgbFrame
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

object RealScreens {
    /** Carrega um print real e reduz à resolução de captura do app (metade). */
    fun load(name: String, scale: Double = 0.5): RgbFrame {
        val src = ImageIO.read(javaClass.getResourceAsStream("/screens/$name.jpg"))
        val w = (src.width * scale).toInt(); val h = (src.height * scale).toInt()
        val dst = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g = dst.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.drawImage(src, 0, 0, w, h, null); g.dispose()
        return RgbFrame(w, h, dst.getRGB(0, 0, w, h, null, 0, w))
    }
}

/**
 * Prints reais do app do Chess.com (Android, 1268x2756, jogando de pretas, tema verde padrão),
 * com o overlay da versão 0.1 desenhado por cima.
 */
class RealScreensTest {
    private data class Case(val file: String, val fen: String, val highlight: Set<String>, val ignore: Set<String> = emptySet())

    private val cases = listOf(
        // Neste print a seta antiga (d7→d5) cobre d5 e não há máscara no teste: ignorar d5.
        Case("real1_after_g3", "rnbqkbnr/pppppppp/8/8/8/6P1/PPPPPP1P/RNBQKBNR b KQkq - 0 1", setOf("g2", "g3"), setOf("d5")),
        Case("real2_after_Bg2", "rnbqkbnr/ppp1pppp/8/3p4/8/6P1/PPPPPPBP/RNBQK1NR b KQkq - 1 2", setOf("f1", "g2")),
        Case("real3_after_Nc3", "r1bqk2r/1pp2ppp/p1n2n2/3pp3/1b6/2N2NP1/PPPPPPBP/R1BQ1RK1 b kq - 1 7", setOf("b5", "c3")),
    )

    @Test fun locatesReadsAndFindsLastMoveHighlight() {
        for (c in cases) {
            val frame = RealScreens.load(c.file)
            val rect = assertNotNull(BoardLocator().locate(frame), c.file)
            // Tabuleiro de largura total, logo abaixo do cabeçalho do bot.
            assertTrue(rect.left <= 2 && rect.size in 628..636 && rect.top in 440..448, "${c.file}: $rect")
            val reader = BoardReader()
            reader.flip(whiteAtBottom = false)
            val obs = reader.observe(frame, rect)
            val pos = Position.fromFen(c.fen)
            for (sq in 0 until 64) {
                if (Square.name(sq) in c.ignore) continue
                assertEquals(Integer.signum(pos[sq]), obs.occupancy[sq], "${c.file}: casa ${Square.name(sq)}")
            }
            assertEquals(c.highlight, obs.highlighted.map { Square.name(it) }.toSet(), c.file)
            assertTrue(!obs.dimmed)
        }
    }
}
