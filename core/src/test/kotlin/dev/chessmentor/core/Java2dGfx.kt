package dev.chessmentor.core

import dev.chessmentor.core.render.Gfx
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D

/** [Gfx] sobre Java2D, para testar e renderizar o overlay fora do Android. */
class Java2dGfx(private val g2: Graphics2D, override val density: Float = 1.5f) : Gfx {
    init {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    }

    private fun set(c: Int) { g2.color = Color(c, true) }
    private fun font(size: Float, bold: Boolean) = Font(Font.SANS_SERIF, if (bold) Font.BOLD else Font.PLAIN, 1).deriveFont(size)

    override fun fillRect(l: Float, t: Float, r: Float, b: Float, color: Int) {
        set(color); g2.fill(java.awt.geom.Rectangle2D.Float(l, t, r - l, b - t))
    }
    override fun fillRoundRect(l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        set(color); g2.fill(RoundRectangle2D.Float(l, t, r - l, b - t, radius * 2, radius * 2))
    }
    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Int) {
        set(color); g2.stroke = BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER)
        g2.draw(Line2D.Float(x1, y1, x2, y2))
    }
    override fun polygon(xs: FloatArray, ys: FloatArray, color: Int) {
        set(color)
        val p = Path2D.Float()
        p.moveTo(xs[0], ys[0]); for (i in 1 until xs.size) p.lineTo(xs[i], ys[i]); p.closePath()
        g2.fill(p)
    }
    override fun fillCircle(cx: Float, cy: Float, r: Float, color: Int) {
        set(color); g2.fill(Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2))
    }
    override fun strokeCircle(cx: Float, cy: Float, r: Float, width: Float, color: Int) {
        set(color); g2.stroke = BasicStroke(width); g2.draw(Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2))
    }
    override fun text(s: String, cx: Float, baseline: Float, size: Float, color: Int, bold: Boolean) {
        set(color); g2.font = font(size, bold)
        g2.drawString(s, cx - g2.fontMetrics.stringWidth(s) / 2f, baseline)
    }
    override fun textWidth(s: String, size: Float, bold: Boolean): Float = g2.getFontMetrics(font(size, bold)).stringWidth(s).toFloat()
}
