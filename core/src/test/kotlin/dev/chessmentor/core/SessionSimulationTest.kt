package dev.chessmentor.core

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.engine.UciEngine
import dev.chessmentor.core.session.FeatureSettings
import dev.chessmentor.core.session.MentorSession
import dev.chessmentor.core.session.OverlayState
import dev.chessmentor.core.render.BoardGeom
import dev.chessmentor.core.render.OverlayPainter
import dev.chessmentor.core.style.AnimationConfig
import dev.chessmentor.core.style.StyleSettings
import java.awt.image.BufferedImage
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

    /**
     * Desenha o overlay REAL (OverlayPainter, animado) por cima do quadro e devolve a máscara,
     * exatamente como o app faz: o que o pintor devolve em `shapes` é o que a visão ignora.
     */
    internal fun paintOverlay(frame: RgbFrame, board: BoardRect, st: OverlayState, painter: OverlayPainter, nowMs: Long): ExclusionMask {
        if (st.board == null) return ExclusionMask.NONE
        val overlay = BufferedImage(frame.width, frame.height, BufferedImage.TYPE_INT_ARGB)
        val g2 = overlay.createGraphics()
        val res = painter.paint(Java2dGfx(g2, 1.4f), st, BoardGeom(board.left.toFloat(), board.top.toFloat(), board.size.toFloat(), st.whiteAtBottom), nowMs)
        g2.dispose()
        val base = BufferedImage(frame.width, frame.height, BufferedImage.TYPE_INT_RGB)
        base.setRGB(0, 0, frame.width, frame.height, frame.pixels, 0, frame.width)
        base.createGraphics().apply { drawImage(overlay, 0, 0, null); dispose() }
        base.getRGB(0, 0, frame.width, frame.height, frame.pixels, 0, frame.width)
        return ShapeMask(res.shapes.rects, res.shapes.segments, res.shapes.polygons)
    }

    /** Cobertura do tabuleiro num intervalo de quadros: menu escurecido do app ou a nossa gaveta. */
    enum class Cover { NONE, APP_MENU, OUR_DRAWER }

    @Test fun suggestionsKeepComingAfterBotReplies() = simulate(Cover.NONE)

    @Test fun survivesChessComMenuOverBoard() = simulate(Cover.APP_MENU)

    @Test fun survivesOurDrawerOverBoard() = simulate(Cover.OUR_DRAWER)

    @Test fun neonGlowWithMaxedAnimationsKeepsTracking() = simulate(
        Cover.NONE, seeds = listOf(7, 23),
        style = StyleSettings().withTheme("neon").copy(
            arrowThickness = 1.3f,
            anim = AnimationConfig(speed = 2f, intensity = 1.6f, typewriter = true),
        ),
    )

    @Test fun paperDashedWithDrawerKeepsTracking() = simulate(
        Cover.OUR_DRAWER, seeds = listOf(11), style = StyleSettings().withTheme("paper"),
    )

    @Test fun staticModeKeepsTracking() = simulate(
        Cover.NONE, seeds = listOf(7), style = StyleSettings().copy(anim = AnimationConfig(enabled = false)),
    )

    private fun simulate(cover: Cover, seeds: List<Int> = listOf(7, 11, 23), movesPerGame: Int = 12, style: StyleSettings = StyleSettings()) {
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
            val painter = OverlayPainter(style)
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
                var mask: ExclusionMask = paintOverlay(frame, board, st, painter, tick * 120L)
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
