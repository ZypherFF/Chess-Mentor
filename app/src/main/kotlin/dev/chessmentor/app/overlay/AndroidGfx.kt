package dev.chessmentor.app.overlay

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import dev.chessmentor.core.render.Gfx

/** [Gfx] on top of the Android Canvas. Swap [canvas] on every frame. */
class AndroidGfx(override val density: Float) : Gfx {
    lateinit var canvas: Canvas

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val rect = RectF()

    override fun fillRect(l: Float, t: Float, r: Float, b: Float, color: Int) {
        fill.color = color; canvas.drawRect(l, t, r, b, fill)
    }

    override fun fillRoundRect(l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        fill.color = color; rect.set(l, t, r, b); canvas.drawRoundRect(rect, radius, radius, fill)
    }

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Int) {
        stroke.color = color; stroke.strokeWidth = width; canvas.drawLine(x1, y1, x2, y2, stroke)
    }

    override fun polygon(xs: FloatArray, ys: FloatArray, color: Int) {
        path.reset()
        path.moveTo(xs[0], ys[0])
        for (i in 1 until xs.size) path.lineTo(xs[i], ys[i])
        path.close()
        fill.color = color; canvas.drawPath(path, fill)
    }

    override fun fillCircle(cx: Float, cy: Float, r: Float, color: Int) {
        fill.color = color; canvas.drawCircle(cx, cy, r, fill)
    }

    override fun strokeCircle(cx: Float, cy: Float, r: Float, width: Float, color: Int) {
        stroke.color = color; stroke.strokeWidth = width; canvas.drawCircle(cx, cy, r, stroke)
    }

    override fun text(s: String, cx: Float, baseline: Float, size: Float, color: Int, bold: Boolean) {
        text.color = color; text.textSize = size
        text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        canvas.drawText(s, cx, baseline, text)
    }

    override fun textWidth(s: String, size: Float, bold: Boolean): Float {
        text.textSize = size
        text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        return text.measureText(s)
    }
}
