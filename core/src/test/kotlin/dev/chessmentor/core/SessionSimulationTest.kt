package dev.chessmentor.core

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.engine.UciEngine
import dev.chessmentor.core.session.FeatureSettings
import dev.chessmentor.core.session.MentorSession
import dev.chessmentor.core.session.OverlayState
import dev.chessmentor.core.vision.ArrowShape
import dev.chessmentor.core.vision.BoardRect
import dev.chessmentor.core.vision.Colors
import dev.chessmentor.core.vision.ExclusionMask
import dev.chessmentor.core.vision.RgbFrame
import dev.chessmentor.core.vision.ShapeMask
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import kotlin.math.hypot
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Simula o uso real: a "tela" é renderizada a cada quadro com o que o overlay desenharia
 * por cima (setas, selo), a sessão recebe o quadro + máscara, o Stockfish analisa e um bot
 * responde. O jogador segue a seta sugerida.
 */
class SessionSimulationTest {
    private val binary = File(System.getenv("STOCKFISH_PATH") ?: "/usr/games/stockfish")

    /** Desenha a sobreposição como o BoardOverlayView faria e devolve a máscara correspondente. */
    internal fun paintOverlay(frame: RgbFrame, board: BoardRect, st: OverlayState): ExclusionMask {
        val sq = board.size / 8f
        val segs = ArrayList<FloatArray>()
        val rects = ArrayList<FloatArray>()
        fun center(s: Int): Pair<Float, Float> {
            val col = if (st.whiteAtBottom) Square.file(s) else 7 - Square.file(s)
            val row = if (st.whiteAtBottom) 7 - Square.rank(s) else Square.rank(s)
            return Pair(board.left + (col + 0.5f) * sq, board.top + (row + 0.5f) * sq)
        }
        fun blend(x: Int, y: Int, c: Int, a: Float) {
            if (x !in 0 until frame.width || y !in 0 until frame.height) return
            val o = frame.pixels[y * frame.width + x]
            fun ch(sh: Int) = (((c shr sh) and 0xFF) * a + ((o shr sh) and 0xFF) * (1 - a)).toInt()
            frame.pixels[y * frame.width + x] = Colors.rgb(ch(16), ch(8), ch(0))
        }
        fun distSeg(x: Float, y: Float, x1: Float, y1: Float, x2: Float, y2: Float): Pair<Float, Float> {
            val dx = x2 - x1; val dy = y2 - y1
            val t = (((x - x1) * dx + (y - y1) * dy) / (dx * dx + dy * dy)).coerceIn(0f, 1f)
            return Pair(hypot(x - (x1 + t * dx), y - (y1 + t * dy)), t)
        }
        st.advice?.arrows?.forEach { a ->
            val (x1, y1) = center(a.from); val (x2, y2) = center(a.to)
            val shape = ArrowShape.of(x1, y1, x2, y2, sq, a.rank == 0)
            for (y in board.top until board.bottom) for (x in board.left until board.right) {
                val (d1, _) = distSeg(x + 0.5f, y + 0.5f, shape.startX, shape.startY, shape.baseX, shape.baseY)
                val (d2, t2) = distSeg(x + 0.5f, y + 0.5f, shape.baseX, shape.baseY, shape.tipX, shape.tipY)
                // +1 px de anti-aliasing como no Android
                if (d1 <= shape.shaftWidth / 2 + 1 || d2 <= shape.headHalfWidth * (1 - t2) + 1) blend(x, y, Colors.rgb(30, 170, 80), 0.78f)
            }
            segs += shape.maskSegments(sq * ArrowShape.MASK_MARGIN_FRACTION)
        }
        st.lastReview?.let { r ->
            val (cx0, cy0) = center(r.move.to)
            val rad = sq * 0.19f
            val cx = cx0 + sq / 2 - rad * 0.7f; val cy = cy0 - sq / 2 + rad * 0.7f
            for (y in (cy - rad).toInt()..(cy + rad).toInt()) for (x in (cx - rad).toInt()..(cx + rad).toInt())
                if (hypot(x - cx, y - cy) <= rad) blend(x, y, r.classification.argb.toInt(), 1f)
            rects += floatArrayOf(cx - rad, cy - rad, cx + rad, cy + rad)
        }
        return ShapeMask(rects, segs)
    }

    /** Cobertura do tabuleiro num intervalo de quadros: menu escurecido do app ou a nossa gaveta. */
    enum class Cover { NONE, APP_MENU, OUR_DRAWER }

    @Test fun suggestionsKeepComingAfterBotReplies() = simulate(Cover.NONE)

    @Test fun survivesChessComMenuOverBoard() = simulate(Cover.APP_MENU)

    @Test fun survivesOurDrawerOverBoard() = simulate(Cover.OUR_DRAWER)

    private fun simulate(cover: Cover, seeds: List<Int> = listOf(7, 11, 23), movesPerGame: Int = 12) {
        assumeTrue(binary.canExecute(), "Stockfish não encontrado")
        for (seed in seeds) for (userIsWhite in listOf(false, true)) {
            val board = BoardRect(0, 300, 536)
            var latest = OverlayState()
            val session = MentorSession(
                engineFactory = { UciEngine.launch(binary, mapOf("Threads" to 1, "Hash" to 16)) },
                publish = { latest = it },
                settings = FeatureSettings(thinkTimeMs = 400),
                log = { println("[sessão] $it") },
            )
            val rnd = Random(seed)
            var truth = Position.start()
            var lastMove: Move? = null
            var waitingTicks = 0
            val userSide = if (userIsWhite) Side.WHITE else Side.BLACK
            var userMoves = 0
            val misses = mutableListOf<String>()
            var tick = 0
            while (userMoves < movesPerGame && tick < 600) {
                tick++
                if (truth.legalMoves().isEmpty()) break // fim de partida
                val frame = FakeScreen.render(truth, width = 536, height = 1170, board = board, whiteBottom = userIsWhite, lastMove = lastMove)
                val st = latest
                // Como o app: sem tabuleiro detectado, o overlay não desenha nada.
                var mask: ExclusionMask = if (st.board != null) paintOverlay(frame, board, st) else ExclusionMask.NONE
                // Entre os quadros 30 e 45 algo cobre o tabuleiro e o bot continua jogando.
                val covered = cover != Cover.NONE && tick in 30..45
                if (covered) {
                    for (i in frame.pixels.indices) {
                        val c = frame.pixels[i]
                        frame.pixels[i] = Colors.rgb(Colors.r(c) / 2, Colors.g(c) / 2, Colors.b(c) / 2)
                    }
                    val top = board.top + board.size / 3
                    for (y in top until frame.height) for (x in 0 until frame.width) frame.pixels[y * frame.width + x] = Colors.rgb(40, 40, 40)
                    if (cover == Cover.OUR_DRAWER) {
                        mask = ShapeMask(listOf(floatArrayOf(0f, top.toFloat(), frame.width.toFloat(), frame.height.toFloat())))
                    }
                }
                session.uiCoveringBoard = covered && cover == Cover.OUR_DRAWER
                val hadBoard = latest.board != null
                session.onFrame(frame, mask)
                if (hadBoard && latest.board == null && !covered) {
                    val dir = File(System.getProperty("java.io.tmpdir"), "chess-sim").apply { mkdirs() }
                    val img = java.awt.image.BufferedImage(frame.width, frame.height, java.awt.image.BufferedImage.TYPE_INT_RGB)
                    img.setRGB(0, 0, frame.width, frame.height, frame.pixels, 0, frame.width)
                    val out = File(dir, "perdido-$tick.png")
                    javax.imageio.ImageIO.write(img, "png", out)
                    println("[diag] quadro salvo em $out")
                }
                Thread.sleep(120)
                if (truth.sideToMove != userSide || (cover != Cover.NONE && tick in 30..45)) {
                    if (truth.sideToMove == userSide) continue
                    // Bot responde rápido (às vezes no mesmo quadro do nosso lance).
                    val m = truth.legalMoves().random(rnd)
                    truth = truth.play(m); lastMove = m
                    println("[bot] ${m.uci()}")
                    continue
                }
                val arrows = latest.advice?.arrows.orEmpty()
                val inSync = session.trackedFen.split(' ')[0] == truth.toFen().split(' ')[0]
                if (arrows.isNotEmpty() && inSync) {
                    val m = Move(arrows[0].from, arrows[0].to).let { mv ->
                        truth.legalMoves().firstOrNull { it.from == mv.from && it.to == mv.to } ?: error("seta ilegal $mv em $truth")
                    }
                    truth = truth.play(m); lastMove = m; userMoves++; waitingTicks = 0
                    println("[usuário segue seta] ${m.uci()}")
                } else if (++waitingTicks > 25) {
                    session.lastObservation?.let { o ->
                        val diffs = (0 until 64).filter { o.occupancy[it] != Integer.signum(truth[it]) }
                            .map { "${Square.name(it)}:lido=${o.occupancy[it]} real=${Integer.signum(truth[it])}" }
                        println("  [diag] diferenças=$diffs destaque=${o.highlighted.map { Square.name(it) }} escurecido=${o.dimmed}")
                    }
                    misses += "sem seta após ${waitingTicks} quadros: rastreado=${session.trackedFen} real=${truth.toFen()} status=${latest.status}"
                    val m = truth.legalMoves().random(rnd)
                    truth = truth.play(m); lastMove = m; userMoves++; waitingTicks = 0
                }
            }
            session.shutdown()
            println("semente $seed usuário ${userSide}: $userMoves lances, falhas=${misses.size}")
            misses.forEach { println("  $it") }
            assertTrue(misses.isEmpty(), "brancas=$userIsWhite: ${misses.firstOrNull()}")
        }
    }
}
