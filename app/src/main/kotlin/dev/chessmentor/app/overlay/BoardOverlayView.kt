package dev.chessmentor.app.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import dev.chessmentor.app.OverlayState
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.review.MoveClass
import dev.chessmentor.core.review.WinChance
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Camada de tela inteira, que não recebe toques, desenhada por cima do tabuleiro do Chess.com.
 * Tudo o que ela desenha é registrado em [shapes] para a visão ignorar esses pixels.
 */
class BoardOverlayView(context: Context) : View(context) {
    /** Retângulos e segmentos desenhados, em coordenadas de TELA. */
    class Shapes(val rects: List<RectF>, val segments: List<FloatArray>)

    @Volatile var shapes = Shapes(emptyList(), emptyList())
        private set

    private var state = OverlayState()
    /** Multiplica coordenadas da captura para chegar em pixels de tela. */
    private var captureToScreen = 1f
    var enabledEvalBar = true

    private val density = resources.displayMetrics.density
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val loc = IntArray(2)

    fun update(state: OverlayState, captureScale: Float) {
        this.state = state
        this.captureToScreen = 1f / captureScale
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val st = state
        val rects = ArrayList<RectF>()
        val segs = ArrayList<FloatArray>()
        val b = st.board
        if (b == null || st.paused) {
            shapes = Shapes(emptyList(), emptyList())
            return
        }
        // A janela pode não começar em (0,0) da tela (recortes de câmera): compensa.
        getLocationOnScreen(loc)
        val ox = -loc[0].toFloat()
        val oy = -loc[1].toFloat()
        val left = b.left * captureToScreen + ox
        val top = b.top * captureToScreen + oy
        val size = b.size * captureToScreen
        val sq = size / 8f

        fun center(square: Int): Pair<Float, Float> {
            val col = if (st.whiteAtBottom) Square.file(square) else 7 - Square.file(square)
            val row = if (st.whiteAtBottom) 7 - Square.rank(square) else Square.rank(square)
            return Pair(left + (col + 0.5f) * sq, top + (row + 0.5f) * sq)
        }
        fun squareRect(square: Int): RectF {
            val (cx, cy) = center(square)
            return RectF(cx - sq / 2, cy - sq / 2, cx + sq / 2, cy + sq / 2)
        }

        val advice = st.advice

        // Setas das melhores jogadas (1ª verde forte, demais mais claras).
        advice?.arrows?.reversed()?.forEach { a ->
            val (x1, y1) = center(a.from)
            val (x2, y2) = center(a.to)
            val color = ARROW_COLORS[a.rank.coerceIn(0, ARROW_COLORS.lastIndex)]
            val w = sq * (if (a.rank == 0) 0.16f else 0.11f)
            drawArrow(canvas, x1, y1, x2, y2, w, color)
            segs += floatArrayOf(x1, y1, x2, y2, w * 1.6f)
            val label = a.label
            if (label != null && a.rank > 0) {
                text.textSize = sq * 0.2f
                canvas.drawText(label, x2, y2 - sq * 0.3f, text)
                rects += RectF(x2 - sq * 0.3f, y2 - sq * 0.55f, x2 + sq * 0.3f, y2 - sq * 0.2f)
            }
        }

        // Cantos marcados: "mova esta peça" (nível de dica PIECE).
        advice?.highlights?.forEach { s -> rects += drawCorners(canvas, squareRect(s), Color.argb(230, 80, 170, 255)) }
        // Perigo (nossas peças penduradas) em vermelho; oportunidades em verde.
        advice?.danger?.forEach { s -> rects += drawCorners(canvas, squareRect(s), Color.argb(240, 240, 60, 50)) }
        advice?.opportunities?.forEach { s -> rects += drawCorners(canvas, squareRect(s), Color.argb(240, 70, 200, 90)) }

        // Selo de classificação do último lance (canto superior direito da casa de destino).
        st.lastReview?.let { r ->
            val rr = squareRect(r.move.to)
            val radius = sq * 0.19f
            val cx = rr.right - radius * 0.7f
            val cy = rr.top + radius * 0.7f
            fill.color = r.classification.argb.toInt()
            canvas.drawCircle(cx, cy, radius, fill)
            text.textSize = radius * (if (r.classification.symbol.length > 1) 0.95f else 1.2f)
            canvas.drawText(r.classification.symbol, cx, cy + text.textSize * 0.36f, text)
            rects += RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        }

        // Barra de avaliação horizontal logo acima do tabuleiro (fora das casas).
        if (enabledEvalBar && st.eval != null) {
            val h = 10 * density
            val bar = RectF(left, top - h - 4 * density, left + size, top - 4 * density)
            val whiteShare = (WinChance.of(st.eval, Side.WHITE) / 100.0).toFloat()
            // Do lado de quem está embaixo: a parte da esquerda é do jogador de baixo.
            val bottomSide = if (st.whiteAtBottom) Side.WHITE else Side.BLACK
            val share = if (bottomSide == Side.WHITE) whiteShare else 1 - whiteShare
            val split = bar.left + bar.width() * share
            fill.color = if (bottomSide == Side.WHITE) Color.rgb(240, 240, 240) else Color.rgb(40, 40, 40)
            canvas.drawRect(bar.left, bar.top, split, bar.bottom, fill)
            fill.color = if (bottomSide == Side.WHITE) Color.rgb(40, 40, 40) else Color.rgb(240, 240, 240)
            canvas.drawRect(split, bar.top, bar.right, bar.bottom, fill)
            val label = st.eval.display() + if (st.depth > 0) "  (d${st.depth})" else ""
            text.textSize = 11 * density
            val tw = text.measureText(label) + 12 * density
            val tag = RectF(bar.centerX() - tw / 2, bar.top - 16 * density, bar.centerX() + tw / 2, bar.top)
            fill.color = Color.argb(200, 20, 20, 20)
            canvas.drawRoundRect(tag, 6 * density, 6 * density, fill)
            canvas.drawText(label, tag.centerX(), tag.bottom - 4 * density, text)
            rects += RectF(bar.left, tag.top, bar.right, bar.bottom)
        }

        // Mensagem do treinador / status, logo abaixo do tabuleiro.
        val msg = st.status ?: advice?.message ?: st.lastReview?.let { r ->
            val base = "${r.san}: ${r.classification.label}"
            if (r.classification >= MoveClass.INACCURACY && r.bestSan != null) "$base — melhor era ${r.bestSan}" else base
        }
        if (msg != null) {
            text.textSize = 13 * density
            val pad = 8 * density
            val w = (text.measureText(msg) + 2 * pad).coerceAtMost(size)
            val box = RectF(left + (size - w) / 2, top + size + 6 * density, left + (size + w) / 2, top + size + 32 * density)
            fill.color = Color.argb(215, 25, 25, 25)
            canvas.drawRoundRect(box, 10 * density, 10 * density, fill)
            canvas.drawText(ellipsize(msg, w - 2 * pad), box.centerX(), box.bottom - 9 * density, text)
            rects += box
        }

        shapes = Shapes(rects, segs)
    }

    private fun drawArrow(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Int) {
        val angle = atan2(y2 - y1, x2 - x1)
        val head = width * 2.2f
        val ex = x2 - cos(angle) * head * 0.9f
        val ey = y2 - sin(angle) * head * 0.9f
        arrowPaint.color = color
        arrowPaint.strokeWidth = width
        canvas.drawLine(x1, y1, ex, ey, arrowPaint)
        headPaint.color = color
        val p = Path()
        p.moveTo(x2, y2)
        p.lineTo(x2 - cos(angle - 0.5f) * head, y2 - sin(angle - 0.5f) * head)
        p.lineTo(x2 - cos(angle + 0.5f) * head, y2 - sin(angle + 0.5f) * head)
        p.close()
        canvas.drawPath(p, headPaint)
    }

    /**
     * Marca uma casa só nos 4 cantos: a visão não amostra os cantos (onde ficam as
     * coordenadas do app), então isso não atrapalha a leitura.
     */
    private fun drawCorners(canvas: Canvas, r: RectF, color: Int): List<RectF> {
        val len = r.width() * 0.16f
        val t = r.width() * 0.05f
        fill.color = color
        val out = ArrayList<RectF>()
        for ((cx, cy) in listOf(r.left to r.top, r.right to r.top, r.left to r.bottom, r.right to r.bottom)) {
            val sx = if (cx == r.left) 1 else -1
            val sy = if (cy == r.top) 1 else -1
            val h = RectF(minOf(cx, cx + sx * len), minOf(cy, cy + sy * t), maxOf(cx, cx + sx * len), maxOf(cy, cy + sy * t))
            val v = RectF(minOf(cx, cx + sx * t), minOf(cy, cy + sy * len), maxOf(cx, cx + sx * t), maxOf(cy, cy + sy * len))
            canvas.drawRect(h, fill)
            canvas.drawRect(v, fill)
            out += h; out += v
        }
        return out
    }

    private fun ellipsize(s: String, maxWidth: Float): String {
        if (text.measureText(s) <= maxWidth) return s
        var t = s
        while (t.length > 3 && text.measureText("$t…") > maxWidth) t = t.dropLast(1)
        return "$t…"
    }

    companion object {
        private val ARROW_COLORS = intArrayOf(
            Color.argb(200, 30, 170, 80),
            Color.argb(170, 60, 130, 220),
            Color.argb(150, 230, 160, 40),
        )
    }
}
