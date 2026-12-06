package dev.chessmentor.core.vision

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** Quadro capturado da tela, pixels ARGB (0xAARRGGBB), linha a linha. */
class RgbFrame(val width: Int, val height: Int, val pixels: IntArray) {
    init {
        require(pixels.size >= width * height)
    }

    operator fun get(x: Int, y: Int): Int = pixels[y * width + x]
}

object Colors {
    fun r(c: Int) = (c shr 16) and 0xFF
    fun g(c: Int) = (c shr 8) and 0xFF
    fun b(c: Int) = c and 0xFF
    fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    /** Luminância perceptual 0–255. */
    fun lum(c: Int): Int = (299 * r(c) + 587 * g(c) + 114 * b(c)) / 1000

    /** Distância de cor simples (soma das diferenças absolutas). */
    fun dist(a: Int, b: Int): Int = abs(r(a) - r(b)) + abs(g(a) - g(b)) + abs(this.b(a) - this.b(b))

    fun maxChannelDist(a: Int, b: Int): Int =
        max(abs(r(a) - r(b)), max(abs(g(a) - g(b)), abs(this.b(a) - this.b(b))))
}

/** Região do tabuleiro em coordenadas do quadro. Tabuleiro sempre quadrado. */
data class BoardRect(val left: Int, val top: Int, val size: Int) {
    val square: Float get() = size / 8f
    val right: Int get() = left + size
    val bottom: Int get() = top + size

    /** Canto superior esquerdo da casa na coluna [col] e linha [row] da TELA (0 = topo). */
    fun squareLeft(col: Int): Float = left + col * square
    fun squareTop(row: Int): Float = top + row * square

    fun scaled(sx: Float, sy: Float, dx: Float = 0f, dy: Float = 0f): BoardRect =
        BoardRect((left * sx + dx).toInt(), (top * sy + dy).toInt(), (size * sx).toInt())
}

/**
 * Pixels que a visão deve ignorar — tipicamente o que o PRÓPRIO overlay desenhou
 * (setas, selos, gaveta), já que a captura de tela também os enxerga.
 */
fun interface ExclusionMask {
    fun excluded(x: Int, y: Int): Boolean

    companion object {
        val NONE = ExclusionMask { _, _ -> false }
    }
}

/** Máscara formada por retângulos e segmentos grossos (setas). Coordenadas do quadro. */
class ShapeMask(
    private val rects: List<FloatArray> = emptyList(),
    /** cada segmento: x1, y1, x2, y2, meia-espessura */
    private val segments: List<FloatArray> = emptyList(),
    /** polígonos CONVEXOS: x1, y1, x2, y2, ... (qualquer sentido) */
    private val polygons: List<FloatArray> = emptyList(),
) : ExclusionMask {
    override fun excluded(x: Int, y: Int): Boolean {
        val px = x.toFloat()
        val py = y.toFloat()
        for (r in rects) if (px >= r[0] && px <= r[2] && py >= r[1] && py <= r[3]) return true
        for (s in segments) if (distToSegment(px, py, s[0], s[1], s[2], s[3]) <= s[4]) return true
        for (poly in polygons) if (insideConvex(px, py, poly)) return true
        return false
    }

    private fun insideConvex(px: Float, py: Float, v: FloatArray): Boolean {
        val n = v.size / 2
        var pos = false
        var neg = false
        for (i in 0 until n) {
            val x1 = v[2 * i]; val y1 = v[2 * i + 1]
            val x2 = v[2 * ((i + 1) % n)]; val y2 = v[2 * ((i + 1) % n) + 1]
            val cross = (x2 - x1) * (py - y1) - (y2 - y1) * (px - x1)
            if (cross > 0f) pos = true else if (cross < 0f) neg = true
            if (pos && neg) return false
        }
        return true
    }

    private fun distToSegment(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0f) 0f else (((px - x1) * dx + (py - y1) * dy) / len2).coerceIn(0f, 1f)
        return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
    }

    val isEmpty: Boolean get() = rects.isEmpty() && segments.isEmpty() && polygons.isEmpty()
}
