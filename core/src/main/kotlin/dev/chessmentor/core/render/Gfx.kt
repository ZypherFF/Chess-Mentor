package dev.chessmentor.core.render

/**
 * Superfície de desenho mínima. O Android implementa com Canvas; os testes com Java2D —
 * assim o mesmo código de overlay roda (e é verificado) fora do aparelho.
 * Cores em ARGB; o alpha já vem aplicado.
 */
interface Gfx {
    /** Pixels por dp. */
    val density: Float
    fun fillRect(l: Float, t: Float, r: Float, b: Float, color: Int)
    fun fillRoundRect(l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int)
    /** Linha com pontas retas (sem arredondar). */
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Int)
    fun polygon(xs: FloatArray, ys: FloatArray, color: Int)
    fun fillCircle(cx: Float, cy: Float, r: Float, color: Int)
    fun strokeCircle(cx: Float, cy: Float, r: Float, width: Float, color: Int)
    /** Texto centralizado em [cx], com a linha de base em [baseline]. */
    fun text(s: String, cx: Float, baseline: Float, size: Float, color: Int, bold: Boolean = true)
    fun textWidth(s: String, size: Float, bold: Boolean = true): Float
}

/** Onde o tabuleiro está, em pixels da superfície de desenho. */
data class BoardGeom(val left: Float, val top: Float, val size: Float, val whiteAtBottom: Boolean) {
    val square: Float get() = size / 8f
}

/** O que o overlay desenhou neste quadro, para a visão ignorar esses pixels. */
class OverlayShapes(
    /** l, t, r, b */
    val rects: List<FloatArray>,
    /** x1, y1, x2, y2, meia-espessura */
    val segments: List<FloatArray>,
    /** polígonos convexos: x1, y1, x2, y2, ... */
    val polygons: List<FloatArray> = emptyList(),
) {
    companion object { val EMPTY = OverlayShapes(emptyList(), emptyList()) }
}

class PaintResult(val shapes: OverlayShapes, val animating: Boolean)
