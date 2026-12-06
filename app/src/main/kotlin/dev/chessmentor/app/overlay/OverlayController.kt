package dev.chessmentor.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.RectF
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import dev.chessmentor.core.session.FeatureSettings
import dev.chessmentor.core.session.OverlayState
import dev.chessmentor.core.style.StyleSettings
import dev.chessmentor.core.vision.ExclusionMask
import dev.chessmentor.core.vision.ShapeMask
import kotlin.math.abs

/**
 * Janelas sobrepostas ao Chess.com:
 *  - camada do tabuleiro (tela inteira, não recebe toques);
 *  - botão flutuante arrastável (♞) que abre/fecha a gaveta de opções;
 *  - gaveta de opções.
 * Tudo segue o [StyleSettings] (tema, cores, animações).
 */
class OverlayController(
    private val context: Context,
    settings: FeatureSettings,
    private var style: StyleSettings,
    private val onSettings: (FeatureSettings) -> Unit,
    private val onStyle: (StyleSettings) -> Unit,
    private val onAction: (DrawerAction) -> Unit,
    /** Avisado quando a gaveta abre/fecha: a leitura do tabuleiro pausa enquanto ela o cobre. */
    private val onDrawerVisible: (Boolean) -> Unit = {},
) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val d = context.resources.displayMetrics.density

    private val boardView = BoardOverlayView(context).apply { showEvalBar = settings.evalBar; setStyle(style) }
    private val boardParams = params(
        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
    )

    private val bubble = BubbleView(context).apply { setStyle(style) }
    private val bubbleSize = bubble.windowSize
    private val bubbleParams = params(
        bubbleSize, bubbleSize,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = context.resources.displayMetrics.widthPixels - bubbleSize - (4 * d).toInt()
        y = (context.resources.displayMetrics.heightPixels * 0.12f).toInt()
    }

    private var drawer = newDrawer(settings)
    private val drawerParams = params(
        (context.resources.displayMetrics.widthPixels * 0.92f).toInt(),
        (context.resources.displayMetrics.heightPixels * 0.62f).toInt(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
    ).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = (16 * d).toInt() }

    private var features = settings
    @Volatile private var drawerOpen = false
    /** A janela da gaveta existe (aberta ou ainda saindo). */
    private var drawerAttached = false
    @Volatile private var drawerRect: RectF? = null
    private var lastState = OverlayState()
    private var shown = false

    private fun newDrawer(s: FeatureSettings) = DrawerView(context, s, style, { f ->
        features = f
        boardView.showEvalBar = f.evalBar
        onSettings(f)
    }, { st -> applyStyle(st); onStyle(st) }, onAction)

    /** Aplica um estilo novo a todas as janelas (também chamado pela gaveta). */
    fun applyStyle(s: StyleSettings) {
        style = s
        boardView.setStyle(s)
        bubble.setStyle(s)
        drawer.setStyle(s)
    }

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
        if (drawerOpen) closeDrawer() else openDrawer()
    }

    private fun openDrawer() {
        drawerOpen = true
        onDrawerVisible(true)
        val slide = style.anim.enabled && style.anim.drawerSlide
        drawer.animate().cancel()
        if (!drawerAttached) {
            drawer.translationY = if (slide) drawerParams.height * 0.35f else 0f
            drawer.alpha = if (slide) 0f else 1f
            wm.addView(drawer, drawerParams)
            drawerAttached = true
        }
        drawer.render(lastState)
        // Máscara conservadora desde já: a gaveta ocupa a janela inteira, mesmo durante a animação.
        val m = context.resources.displayMetrics
        drawerRect = RectF(
            (m.widthPixels - drawerParams.width) / 2f, (m.heightPixels - drawerParams.height - drawerParams.y).toFloat(),
            (m.widthPixels + drawerParams.width) / 2f, (m.heightPixels - drawerParams.y).toFloat(),
        )
        if (slide) drawer.animate().translationY(0f).alpha(1f).setDuration((260 / style.anim.speed).toLong())
            .setInterpolator(DecelerateInterpolator(1.6f)).start()
        else { drawer.translationY = 0f; drawer.alpha = 1f }
    }

    fun closeDrawer() {
        if (!drawerOpen) return
        drawerOpen = false
        val finish = {
            if (!drawerOpen && drawerAttached) {
                runCatching { wm.removeView(drawer) }
                drawerAttached = false
                drawerRect = null
                onDrawerVisible(false)
            }
        }
        drawer.animate().cancel()
        if (style.anim.enabled && style.anim.drawerSlide) {
            drawer.animate().translationY(drawerParams.height * 0.35f).alpha(0f)
                .setDuration((200 / style.anim.speed).toLong()).setInterpolator(DecelerateInterpolator())
                .withEndAction(finish).start()
        } else finish()
    }

    fun render(state: OverlayState, captureScale: Float) {
        lastState = state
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
        val loc = boardOrigin
        val ox = loc[0]; val oy = loc[1]
        val rects = ArrayList<FloatArray>()
        for (r in shapes.rects) {
            rects += floatArrayOf((r[0] + ox) * captureScale, (r[1] + oy) * captureScale, (r[2] + ox) * captureScale, (r[3] + oy) * captureScale)
        }
        // O botão ♞ inteiro (inclui o anel que respira).
        rects += floatArrayOf(
            bubbleParams.x * captureScale, bubbleParams.y * captureScale,
            (bubbleParams.x + bubbleSize) * captureScale, (bubbleParams.y + bubbleSize) * captureScale,
        )
        drawerRect?.let { rects += floatArrayOf(it.left * captureScale, it.top * captureScale, it.right * captureScale, it.bottom * captureScale) }
        val segs = shapes.segments.map { s ->
            floatArrayOf((s[0] + ox) * captureScale, (s[1] + oy) * captureScale, (s[2] + ox) * captureScale, (s[3] + oy) * captureScale, s[4] * captureScale)
        }
        val polys = shapes.polygons.map { p ->
            FloatArray(p.size) { i -> (p[i] + if (i % 2 == 0) ox else oy) * captureScale }
        }
        val m = ShapeMask(rects, segs, polys)
        return if (m.isEmpty) ExclusionMask.NONE else m
    }

    /** Onde a camada do tabuleiro começa na tela (as formas são relativas a ela). Atualizado na thread de UI. */
    @Volatile private var boardOrigin = floatArrayOf(0f, 0f)

    fun hide() {
        if (!shown) return
        drawer.animate().cancel()
        if (drawerAttached) runCatching { wm.removeView(drawer) }
        drawerAttached = false
        drawerOpen = false
        drawerRect = null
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
