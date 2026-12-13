package dev.chessmentor.core.vision

import kotlin.math.hypot

/**
 * Overlay arrow geometry, shared by the painter and the vision mask.
 *
 * The arrow leaves the edge of the source piece and ends just past the EDGE of the target
 * square, so both pieces stay visible and the move is detected with the arrow still on screen.
 */
data class ArrowShape(
    val startX: Float, val startY: Float,
    /** Base of the head (where the shaft ends). */
    val baseX: Float, val baseY: Float,
    val tipX: Float, val tipY: Float,
    val shaftWidth: Float,
    val headHalfWidth: Float,
) {
    /**
     * Oriented polygons (shaft and head) covering the arrow with [margin] of slack. Tighter than
     * round segments, so they do not reach the target center. [headExtra] widens the head.
     */
    fun maskPolygons(margin: Float, shaftExtra: Float = 0f, headExtra: Float = 0f): List<FloatArray> {
        val dx = tipX - startX; val dy = tipY - startY
        val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
        val ux = dx / len; val uy = dy / len
        val px = -uy; val py = ux
        val sw = shaftWidth / 2 + margin + shaftExtra
        val hw = headHalfWidth + margin + headExtra
        val hm = margin + headExtra
        val shaft = floatArrayOf(
            startX - ux * margin + px * sw, startY - uy * margin + py * sw,
            baseX + ux * margin + px * sw, baseY + uy * margin + py * sw,
            baseX + ux * margin - px * sw, baseY + uy * margin - py * sw,
            startX - ux * margin - px * sw, startY - uy * margin - py * sw,
        )
        val head = floatArrayOf(
            tipX + ux * hm * 2f, tipY + uy * hm * 2f,
            baseX - ux * hm + px * hw, baseY - uy * hm + py * hw,
            baseX - ux * hm - px * hw, baseY - uy * hm - py * hw,
        )
        return listOf(shaft, head)
    }

    /** Segments (x1, y1, x2, y2, half-width) covering the arrow, with anti-aliasing slack. */
    fun maskSegments(margin: Float): List<FloatArray> = listOf(
        floatArrayOf(startX, startY, baseX, baseY, shaftWidth / 2 + margin),
        floatArrayOf(baseX, baseY, tipX, tipY, headHalfWidth + margin),
    )

    companion object {
        /**
         * [x1],[y1] / [x2],[y2]: source and target centers; [square]: square side.
         * [primary]: the best-move arrow is slightly thicker.
         */
        fun of(x1: Float, y1: Float, x2: Float, y2: Float, square: Float, primary: Boolean, thickness: Float = 1f): ArrowShape {
            val len = hypot(x2 - x1, y2 - y1).coerceAtLeast(1f)
            val ux = (x2 - x1) / len
            val uy = (y2 - y1) / len
            val start = square * 0.30f
            // The head only enters ~0.2 square into the target, keeping the center piece visible.
            val tipBack = square * 0.30f
            val head = square * 0.22f
            val sx = x1 + ux * start
            val sy = y1 + uy * start
            val tx = x2 - ux * tipBack
            val ty = y2 - uy * tipBack
            val bx = tx - ux * head
            val by = ty - uy * head
            return ArrowShape(
                sx, sy, bx, by, tx, ty,
                shaftWidth = square * (if (primary) 0.11f else 0.08f) * thickness,
                headHalfWidth = square * (if (primary) 0.16f else 0.13f) * thickness,
            )
        }

        const val MASK_MARGIN_FRACTION = 0.03f
    }
}
