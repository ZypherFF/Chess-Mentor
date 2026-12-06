package dev.chessmentor.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import dev.chessmentor.app.overlay.AndroidGfx
import dev.chessmentor.core.chess.Piece
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.render.BoardGeom
import dev.chessmentor.core.render.Demo
import dev.chessmentor.core.render.DemoScene
import dev.chessmentor.core.render.OverlayPainter
import dev.chessmentor.core.style.StyleSettings

/**
 * Prévia ao vivo: um tabuleiro de mentira (cores do Chess.com) com o MESMO desenhista do overlay real
 * por cima — o que aparece aqui é o que aparece na partida, animações incluídas.
 */
class StylePreviewView(context: Context) : View(context) {
    private val painter = OverlayPainter()
    private val gfx = AndroidGfx(resources.displayMetrics.density)
    private val position = Demo.position
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT }
    private val tick = Runnable { invalidate() }
    private var sceneStart = SystemClock.uptimeMillis()
    private var autoIndex = 0

    /** null = alterna sozinha entre as cenas. */
    var scene: DemoScene? = null
        set(v) { field = v; replay() }

    fun setStyle(s: StyleSettings) {
        painter.style = s
        invalidate()
    }

    /** Repete a animação da cena atual do começo. */
    fun replay() {
        painter.reset()
        sceneStart = SystemClock.uptimeMillis()
        invalidate()
    }

    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w)
        setMeasuredDimension(width, (width * 1.12f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val w = width.toFloat()
        canvas.drawColor(0xFF262522.toInt())
        val size = w * 0.86f
        val left = w * 0.09f
        val top = w * 0.02f
        val sq = size / 8f

        // tabuleiro
        for (r in 0 until 8) for (c in 0 until 8) {
            fill.color = if ((r + c) % 2 == 0) 0xFFEEEED2.toInt() else 0xFF769656.toInt()
            canvas.drawRect(left + c * sq, top + r * sq, left + (c + 1) * sq, top + (r + 1) * sq, fill)
        }
        for (s in 0 until 64) {
            val p = position[s]
            if (p != 0) drawPiece(canvas, Piece.type(p), Piece.sideOf(p) == Side.WHITE, left + Square.file(s) * sq, top + (7 - Square.rank(s)) * sq, sq)
        }

        // cena (automática: troca a cada 4,5 s)
        val chosen = scene
        if (chosen == null && now - sceneStart > 4500) {
            autoIndex++
            painter.reset()
            sceneStart = now
        }
        val st = Demo.state(chosen ?: DemoScene.entries[autoIndex % DemoScene.entries.size])
        gfx.canvas = canvas
        painter.paint(gfx, st, BoardGeom(left, top, size, true), now)
        removeCallbacks(tick)
        postDelayed(tick, 33)
    }

    private fun drawPiece(c: Canvas, type: Int, white: Boolean, x: Float, y: Float, sq: Float) {
        val cx = x + sq / 2f
        val body = if (white) 0xFFFFFFFF.toInt() else 0xFF222222.toInt()
        val edge = if (white) 0xFF222222.toInt() else 0xFFDDDDDD.toInt()
        if (type == Piece.PAWN) {
            fill.color = edge
            c.drawCircle(cx, y + sq * 0.38f, sq * 0.2f, fill)
            c.drawRoundRect(cx - sq * 0.24f, y + sq * 0.52f, cx + sq * 0.24f, y + sq * 0.8f, sq * 0.1f, sq * 0.1f, fill)
            fill.color = body
            c.drawCircle(cx, y + sq * 0.38f, sq * 0.17f, fill)
            c.drawRoundRect(cx - sq * 0.21f, y + sq * 0.55f, cx + sq * 0.21f, y + sq * 0.77f, sq * 0.08f, sq * 0.08f, fill)
            return
        }
        val ch = when (type) { Piece.KNIGHT -> "♞"; Piece.BISHOP -> "♝"; Piece.ROOK -> "♜"; Piece.QUEEN -> "♛"; else -> "♚" }
        glyph.textSize = sq * 0.86f
        outline.textSize = sq * 0.86f
        outline.strokeWidth = sq * 0.07f
        val by = y + sq * 0.78f
        outline.color = edge
        c.drawText(ch, cx, by, outline)
        glyph.color = body
        c.drawText(ch, cx, by, glyph)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }
}
