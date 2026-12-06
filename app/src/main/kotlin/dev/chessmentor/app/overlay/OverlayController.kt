package dev.chessmentor.app.overlay

import dev.chessmentor.core.session.FeatureSettings
import dev.chessmentor.core.session.OverlayState
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import dev.chessmentor.core.vision.ExclusionMask
import dev.chessmentor.core.vision.ShapeMask
import kotlin.math.abs

/**
 * Janelas sobrepostas ao Chess.com:
 *  - camada do tabuleiro (tela inteira, não recebe toques);
 *  - botão flutuante arrastável (♞) que abre/fecha a gaveta de opções;
 *  - gaveta de opções.
 */
class OverlayController(
    private val context: Context,
    settings: FeatureSettings,
    private val onSettings: (FeatureSettings) -> Unit,
    private val onAction: (DrawerAction) -> Unit,
    /** Avisado quando a gaveta abre/fecha: a leitura do tabuleiro pausa enquanto ela o cobre. */
    private val onDrawerVisible: (Boolean) -> Unit = {},
) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val d = context.resources.displayMetrics.density

    private val boardView = BoardOverlayView(context).apply { enabledEvalBar = settings.evalBar }
    private val boardParams = params(
        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
    )

    private val bubble = TextView(context).apply {
        text = "♞"
        textSize = 24f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.rgb(129, 182, 76))
            setStroke((2 * d).toInt(), Color.WHITE)
        }
        elevation = 8 * d
    }
    private val bubbleSize = (52 * d).toInt()
    private val bubbleParams = params(
        bubbleSize, bubbleSize,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = context.resources.displayMetrics.widthPixels - bubbleSize - (8 * d).toInt()
        y = (context.resources.displayMetrics.heightPixels * 0.12f).toInt()
    }

    private val drawer = DrawerView(context, settings, { s ->
        boardView.enabledEvalBar = s.evalBar
        onSettings(s)
    }, onAction)
    private val drawerParams = params(
        (context.resources.displayMetrics.widthPixels * 0.92f).toInt(),
        (context.resources.displayMetrics.heightPixels * 0.62f).toInt(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
    ).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = (16 * d).toInt() }

    @Volatile private var drawerOpen = false
    @Volatile private var drawerRect: RectF? = null
    private var shown = false

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (shown) return
        wm.addView(boardView, boardParams)
        wm.addView(bubble, bubbleParams)
        shown = true

        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        bubble.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = bubbleParams.x; startY = bubbleParams.y; moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dx) + abs(dy) > 12 * d) moved = true
                    if (moved) {
                        bubbleParams.x = startX + dx.toInt(); bubbleParams.y = startY + dy.toInt()
                        wm.updateViewLayout(bubble, bubbleParams)
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) toggleDrawer()
            }
            true
        }
    }

    fun toggleDrawer() {
        if (drawerOpen) closeDrawer() else {
            wm.addView(drawer, drawerParams)
            drawerOpen = true
            onDrawerVisible(true)
            drawer.post {
                val loc = IntArray(2)
                drawer.getLocationOnScreen(loc)
                drawerRect = RectF(loc[0].toFloat(), loc[1].toFloat(), (loc[0] + drawer.width).toFloat(), (loc[1] + drawer.height).toFloat())
            }
        }
    }

    fun closeDrawer() {
        if (!drawerOpen) return
        wm.removeView(drawer)
        drawerOpen = false
        drawerRect = null
        onDrawerVisible(false)
    }

    fun render(state: OverlayState, captureScale: Float) {
        boardView.update(state, captureScale)
        val loc = IntArray(2)
        boardView.getLocationOnScreen(loc)
        boardOrigin = floatArrayOf(loc[0].toFloat(), loc[1].toFloat())
        if (drawerOpen) drawer.render(state)
        bubble.alpha = if (state.paused) 0.5f else 1f
    }

    /**
     * Pixels que a captura vai "ver" vindos do próprio overlay, convertidos para as
     * coordenadas da captura (que é a tela reduzida por [captureScale]).
     */
    fun mask(captureScale: Float): ExclusionMask {
        val shapes = boardView.shapes
        val rects = ArrayList<FloatArray>()
        val loc = boardOrigin
        fun add(r: RectF, ox: Float = 0f, oy: Float = 0f) {
            rects += floatArrayOf((r.left + ox) * captureScale, (r.top + oy) * captureScale, (r.right + ox) * captureScale, (r.bottom + oy) * captureScale)
        }
        shapes.rects.forEach { add(it, loc[0], loc[1]) }
        add(RectF(bubbleParams.x.toFloat(), bubbleParams.y.toFloat(), (bubbleParams.x + bubbleSize).toFloat(), (bubbleParams.y + bubbleSize).toFloat()))
        drawerRect?.let { add(it) }
        val segs = shapes.segments.map { s ->
            floatArrayOf((s[0] + loc[0]) * captureScale, (s[1] + loc[1]) * captureScale, (s[2] + loc[0]) * captureScale, (s[3] + loc[1]) * captureScale, s[4] * captureScale)
        }
        val m = ShapeMask(rects, segs)
        return if (m.isEmpty) ExclusionMask.NONE else m
    }

    /** Onde a camada do tabuleiro começa na tela (as formas são relativas a ela). Atualizado na thread de UI. */
    @Volatile private var boardOrigin = floatArrayOf(0f, 0f)

    fun hide() {
        if (!shown) return
        closeDrawer()
        runCatching { wm.removeView(bubble) }
        runCatching { wm.removeView(boardView) }
        shown = false
    }

    private fun params(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT,
    ).apply {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
}
