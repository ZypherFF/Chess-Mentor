package dev.chessmentor.app.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import dev.chessmentor.core.style.ColorMath
import dev.chessmentor.core.style.ColorSlot
import dev.chessmentor.core.style.Easing
import dev.chessmentor.core.style.StyleSettings

/** Botão flutuante ♞: círculo no tema escolhido e, se ligado, um anel que "respira". */
class BubbleView(context: Context) : View(context) {
    private val d = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    private val redraw = Runnable { invalidate() }
    private var style = StyleSettings()

    /** Diâmetro do círculo; a janela é maior para caber o anel. */
    val circleSize get() = 52 * d
    val windowSize get() = (76 * d).toInt()

    fun setStyle(s: StyleSettings) { style = s; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = circleSize / 2f
        val op = style.overlayOpacity.coerceAtLeast(0.6f)
        val bg = style.color(ColorSlot.BUBBLE_BG)
        val ic = style.color(ColorSlot.BUBBLE_ICON)
        val a = style.anim
        val breathe = a.enabled && a.bubbleBreath
        if (breathe) {
            val t = Easing.breathe(SystemClock.uptimeMillis(), (380f / a.speed).toLong())
            ring.color = ColorMath.scaleAlpha(bg, (0.55f * (1f - t)) * op)
            ring.strokeWidth = 2.5f * d
            canvas.drawCircle(cx, cy, r + (3f + 8f * t * a.intensity.coerceAtMost(1.2f)) * d, ring)
        }
        fill.color = ColorMath.scaleAlpha(bg, op)
        canvas.drawCircle(cx, cy, r, fill)
        ring.color = ColorMath.scaleAlpha(ColorMath.readableOn(bg), 0.9f * op)
        ring.strokeWidth = 2f * d
        canvas.drawCircle(cx, cy, r - d, ring)
        icon.color = ic
        icon.textSize = 26f * d
        canvas.drawText("♞", cx, cy - (icon.ascent() + icon.descent()) / 2f, icon)
        removeCallbacks(redraw)
        if (breathe) postDelayed(redraw, 33)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(redraw)
        super.onDetachedFromWindow()
    }
}
