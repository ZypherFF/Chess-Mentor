package dev.chessmentor.core.vision

import kotlin.math.hypot

/**
 * Geometria das setas do overlay, compartilhada entre o desenho (app) e a máscara da visão.
 *
 * A seta sai da borda da peça de origem e termina logo depois da BORDA da casa de destino.
 * Assim as peças das duas casas continuam visíveis para a leitura: quando o jogador faz
 * o lance sugerido, a visão enxerga a mudança mesmo com a seta ainda na tela.
 */
data class ArrowShape(
    val startX: Float, val startY: Float,
    /** Base da ponta (onde o corpo termina). */
    val baseX: Float, val baseY: Float,
    val tipX: Float, val tipY: Float,
    val shaftWidth: Float,
    val headHalfWidth: Float,
) {
    /**
     * Polígonos orientados (haste + ponta) que cobrem a seta com [margin] de folga.
     * Bem mais justos que segmentos redondos: não invadem o centro da casa de destino.
     * [headExtra] alarga a ponta (brilho, mola de entrada).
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

    /** Segmentos (x1, y1, x2, y2, meia-espessura) que cobrem a seta, com folga para anti-aliasing. */
    fun maskSegments(margin: Float): List<FloatArray> = listOf(
        floatArrayOf(startX, startY, baseX, baseY, shaftWidth / 2 + margin),
        floatArrayOf(baseX, baseY, tipX, tipY, headHalfWidth + margin),
    )

    companion object {
        /**
         * [x1],[y1] / [x2],[y2]: centros das casas de origem e destino; [square]: lado da casa.
         * [primary]: a seta do melhor lance é um pouco mais grossa.
         */
        fun of(x1: Float, y1: Float, x2: Float, y2: Float, square: Float, primary: Boolean, thickness: Float = 1f): ArrowShape {
            val len = hypot(x2 - x1, y2 - y1).coerceAtLeast(1f)
            val ux = (x2 - x1) / len
            val uy = (y2 - y1) / len
            val start = square * 0.30f
            // A ponta entra só ~0,2 casa no destino: a peça no centro continua visível.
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
