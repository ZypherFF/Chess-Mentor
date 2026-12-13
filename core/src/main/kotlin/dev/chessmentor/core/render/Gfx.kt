package dev.chessmentor.core.render

/**
 * Minimal drawing surface. Android implements it with Canvas and the tests with Java2D,
 * so the same overlay code runs (and is verified) off the device.
 * Colors are ARGB with alpha already applied.
 */
interface Gfx {
    /** Pixels per dp. */
    val density: Float
    fun fillRect(l: Float, t: Float, r: Float, b: Float, color: Int)
    fun fillRoundRect(l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int)
    /** Line with flat (butt) caps. */
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Int)
    fun polygon(xs: FloatArray, ys: FloatArray, color: Int)
    fun fillCircle(cx: Float, cy: Float, r: Float, color: Int)
    fun strokeCircle(cx: Float, cy: Float, r: Float, width: Float, color: Int)
    /** Text centered on [cx] with its baseline at [baseline]. */
    fun text(s: String, cx: Float, baseline: Float, size: Float, color: Int, bold: Boolean = true)
    fun textWidth(s: String, size: Float, bold: Boolean = true): Float
}

/** Board location, in drawing surface pixels. */
data class BoardGeom(val left: Float, val top: Float, val size: Float, val whiteAtBottom: Boolean) {
    val square: Float get() = size / 8f
}

/** What the overlay drew in this frame, so the vision code can ignore those pixels. */
class OverlayShapes(
    /** l, t, r, b */
    val rects: List<FloatArray>,
    /** x1, y1, x2, y2, half-width */
    val segments: List<FloatArray>,
    /** Convex polygons: x1, y1, x2, y2, ... */
    val polygons: List<FloatArray> = emptyList(),
) {
    companion object { val EMPTY = OverlayShapes(emptyList(), emptyList()) }
}

class PaintResult(val shapes: OverlayShapes, val animating: Boolean)
