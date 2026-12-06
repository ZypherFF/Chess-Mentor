package dev.chessmentor.app.overlay

import android.content.Context
import android.os.SystemClock
import android.view.View
import dev.chessmentor.core.render.BoardGeom
import dev.chessmentor.core.render.OverlayPainter
import dev.chessmentor.core.render.OverlayShapes
import dev.chessmentor.core.session.OverlayState
import dev.chessmentor.core.style.StyleSettings

/**
 * Camada de tela inteira, que não recebe toques, desenhada por cima do tabuleiro do Chess.com.
 * Todo o desenho (tema, animações, geometria) vem do [OverlayPainter] do núcleo; esta view só
 * entrega o Canvas e agenda os quadros da animação (~30 fps, e só enquanto algo se mexe).
 */
class BoardOverlayView(context: Context) : View(context) {
    /** O que foi desenhado no último quadro, em coordenadas desta view. */
    @Volatile var shapes: OverlayShapes = OverlayShapes.EMPTY
        private set

    private val painter = OverlayPainter()
    private val gfx = AndroidGfx(resources.displayMetrics.density)
    private var state = OverlayState()
    /** Multiplica coordenadas da captura para chegar em pixels de tela. */
    private var captureToScreen = 1f
    private val loc = IntArray(2)
    private val redraw = Runnable { invalidate() }

    var showEvalBar: Boolean
        get() = painter.showEvalBar
        set(value) { painter.showEvalBar = value; invalidate() }

    fun setStyle(style: StyleSettings) {
        painter.style = style
        invalidate()
    }

    fun update(state: OverlayState, captureScale: Float) {
        this.state = state
        this.captureToScreen = 1f / captureScale
        invalidate()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        val st = state
        val b = st.board
        if (b == null || st.paused) {
            shapes = OverlayShapes.EMPTY
            return
        }
        // A janela pode não começar em (0,0) da tela (recortes de câmera): compensa.
        getLocationOnScreen(loc)
        val geom = BoardGeom(
            b.left * captureToScreen - loc[0], b.top * captureToScreen - loc[1],
            b.size * captureToScreen, st.whiteAtBottom,
        )
        gfx.canvas = canvas
        val result = painter.paint(gfx, st, geom, SystemClock.uptimeMillis())
        shapes = result.shapes
        removeCallbacks(redraw)
        if (result.animating) postDelayed(redraw, FRAME_MS)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(redraw)
        super.onDetachedFromWindow()
    }

    companion object {
        private const val FRAME_MS = 33L
    }
}
