package dev.chessmentor.core.render

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Position
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.engine.Score
import dev.chessmentor.core.hints.Advice
import dev.chessmentor.core.hints.Arrow
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.i18n.Tr
import dev.chessmentor.core.review.MoveClass
import dev.chessmentor.core.review.MoveReview
import dev.chessmentor.core.session.OverlayState

/** Cenas de demonstração para a prévia de estilos (e testes). */
enum class DemoScene(private val tr: Tr) {
    ARROWS(L.tr("Arrows", "Setas", "Flechas")),
    DANGER(L.tr("Hanging piece", "Peça pendurada", "Pieza colgada")),
    OPPORTUNITY(L.tr("Free capture", "Captura de graça", "Captura gratis")),
    BRILLIANT(L.tr("Brilliant move", "Lance brilhante", "Jugada brillante")),
    GREAT(L.tr("Great move", "Lance ótimo", "Muy buena jugada")),
    BLUNDER(L.tr("Blunder", "Capivarada", "Error grave"));

    val label: String get() = tr.get()
}

object Demo {
    /** Meio-jogo de uma Italiana: brancas jogam. */
    const val FEN = "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R w KQkq - 6 5"
    val position: Position get() = Position.fromFen(FEN)

    private fun sq(n: String) = Square.parse(n)

    private fun review(uci: String, san: String, cls: MoveClass, best: String?, eval: Int) = MoveReview(
        ply = 9, side = Side.WHITE, move = Move.parseUci(uci), san = san, classification = cls,
        winBefore = 55.0, winAfter = if (cls == MoveClass.BLUNDER) 12.0 else 62.0, accuracy = 80.0,
        bestMove = null, bestSan = best, evalAfter = Score.Cp(eval),
    )

    fun state(scene: DemoScene): OverlayState {
        val base = OverlayState(whiteAtBottom = true, player = Side.WHITE, depth = 19, moveCount = 9)
        return when (scene) {
            DemoScene.ARROWS -> base.copy(
                eval = Score.Cp(60),
                advice = Advice(
                    listOf(Arrow(sq("f3"), sq("g5"), 0), Arrow(sq("d2"), sq("d3"), 1), Arrow(sq("e1"), sq("g1"), 2)),
                    emptyList(), emptyList(), emptyList(), null,
                ),
            )
            DemoScene.DANGER -> base.copy(
                eval = Score.Cp(-30),
                advice = Advice(listOf(Arrow(sq("c4"), sq("b3"), 0)), emptyList(), listOf(sq("c4"), sq("f3")), emptyList(), L.t("Careful: bishop on c4 under attack", "Atenção: bispo em c4 sob ataque", "Atención: alfil en c4 bajo ataque")),
            )
            DemoScene.OPPORTUNITY -> base.copy(
                eval = Score.Cp(210),
                advice = Advice(listOf(Arrow(sq("c4"), sq("f7"), 0)), emptyList(), emptyList(), listOf(sq("f7")), L.t("There is free material on the board.", "Há material de graça no tabuleiro.", "Hay material gratis en el tablero.")),
            )
            DemoScene.BRILLIANT -> base.copy(
                eval = Score.Cp(180),
                lastReview = review("f3g5", "Ng5", MoveClass.BRILLIANT, null, 180),
            )
            DemoScene.GREAT -> base.copy(
                eval = Score.Cp(90),
                lastReview = review("c3d5", "Nd5", MoveClass.GREAT, null, 90),
            )
            DemoScene.BLUNDER -> base.copy(
                eval = Score.Cp(-340),
                lastReview = review("c4f7", "Bxf7+", MoveClass.BLUNDER, "O-O", -340),
            )
        }
    }
}
