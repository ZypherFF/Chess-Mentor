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
 * Full-screen, touch-transparent layer drawn over the Chess.com board.
 * All drawing comes from the core [OverlayPainter]; this view only provides the Canvas
 * and schedules animation frames (~30 fps, and only while something is moving).
 */
class BoardOverlayView(context: Context) : View(context) {
    /** What was drawn in the last frame, in this view's coordinates. */
    @Volatile var shapes: OverlayShapes = OverlayShapes.EMPTY
        private set

    private val painter = OverlayPainter()
    private val gfx = AndroidGfx(resources.displayMetrics.density)
    private var state = OverlayState()
    /** Multiply capture coordinates by this to get screen pixels. */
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
        // The window may not start at screen (0,0) because of camera cutouts: compensate.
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
