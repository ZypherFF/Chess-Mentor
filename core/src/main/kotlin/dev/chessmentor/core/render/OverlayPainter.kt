package dev.chessmentor.core.render

import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.review.MoveClass
import dev.chessmentor.core.review.WinChance
import dev.chessmentor.core.session.OverlayState
import dev.chessmentor.core.style.ArrowEntrance
import dev.chessmentor.core.style.ArrowStyle
import dev.chessmentor.core.style.ColorMath
import dev.chessmentor.core.style.ColorSlot
import dev.chessmentor.core.style.Easing
import dev.chessmentor.core.style.StyleSettings
import dev.chessmentor.core.style.Theme
import dev.chessmentor.core.vision.ArrowShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Desenha tudo o que fica por cima do tabuleiro — setas, selo do lance, alertas, barra de
 * avaliação e mensagem — com tema e animações. É puro Kotlin: o app usa uma [Gfx] do Canvas
 * do Android, os testes usam Java2D.
 *
 * Regra de ouro: as marcas nunca podem atrapalhar a leitura do tabuleiro pela visão.
 *  - nada é desenhado sobre o CENTRO das casas (setas ficam entre as peças, alertas só nos cantos);
 *  - tudo o que é desenhado volta em [PaintResult.shapes] (geometria exata do quadro atual,
 *    com folga), e a visão ignora esses pixels.
 */
class OverlayPainter(style: StyleSettings = StyleSettings()) {
    var style: StyleSettings = style
        set(value) { field = value; theme = value.theme }
    private var theme: Theme = style.theme

    private val anim get() = style.anim

    /** Opção da gaveta: mostrar ou esconder a barra de avaliação. */
    var showEvalBar: Boolean = true

    // ----------------------------------------------------------- estado das animações
    private var arrowKey: String? = null
    private var arrowStart = 0L
    private val dangerStart = HashMap<Int, Long>()
    private val oppStart = HashMap<Int, Long>()
    private val hintStart = HashMap<Int, Long>()
    private var reviewKey: String? = null
    private var reviewStart = 0L
    private var evalFrom = 0.5f
    private var evalTo = Float.NaN
    private var evalStart = 0L
    private var msgText: String? = null
    private var msgStart = 0L

    /** Esquece as animações em andamento (ex.: nova partida): tudo que aparecer entra de novo. */
    fun reset() {
        arrowKey = null; reviewKey = null; msgText = null; evalTo = Float.NaN
        dangerStart.clear(); oppStart.clear(); hintStart.clear()
    }

    // ----------------------------------------------------------- utilidades
    private fun prog(start: Long, now: Long, durMs: Long): Float {
        if (!anim.enabled) return 1f
        return Easing.clamp01((now - start) * anim.speed / durMs)
    }

    private fun col(c: Int) = ColorMath.scaleAlpha(c, style.overlayOpacity)
    private fun slot(s: ColorSlot) = col(theme.color(s))
    private fun rect(l: Float, t: Float, r: Float, b: Float, margin: Float) = floatArrayOf(l - margin, t - margin, r + margin, b + margin)

    private fun message(st: OverlayState): String? = st.status ?: st.advice?.message ?: st.lastReview?.let { r ->
        val base = "${r.san}: ${r.classification.label}"
        if (r.classification >= MoveClass.INACCURACY && r.bestSan != null) "$base — ${L.t("best was", "melhor era", "lo mejor era")} ${r.bestSan}" else base
    }

    private fun observe(st: OverlayState, now: Long) {
        val arrows = st.advice?.arrows.orEmpty()
        val key = "${st.moveCount}:${arrows.firstOrNull()?.let { "${it.from}-${it.to}" }}:${arrows.size}"
        if (key != arrowKey) { arrowKey = key; arrowStart = now }

        fun track(map: HashMap<Int, Long>, squares: Collection<Int>?) {
            val set = squares.orEmpty().toSet()
            map.keys.retainAll(set)
            for (s in set) map.putIfAbsent(s, now)
        }
        track(dangerStart, st.advice?.danger)
        track(oppStart, st.advice?.opportunities)
        track(hintStart, st.advice?.highlights)

        val rk = st.lastReview?.let { "${it.ply}:${it.move.uci()}:${it.classification}" }
        if (rk != reviewKey) { reviewKey = rk; reviewStart = now }

        val target = st.eval?.let { (WinChance.of(it, Side.WHITE) / 100.0).toFloat() }
        if (target == null) evalTo = Float.NaN
        else if (evalTo.isNaN()) { evalFrom = target; evalTo = target; evalStart = now }
        else if (kotlin.math.abs(target - evalTo) > 0.0005f) {
            evalFrom = shownEval(now); evalTo = target; evalStart = now
        }

        val msg = message(st)
        if (msg != msgText) { msgText = msg; msgStart = now }
    }

    private fun shownEval(now: Long): Float =
        if (!anim.evalTween) evalTo else Easing.lerp(evalFrom, evalTo, Easing.outCubic(prog(evalStart, now, 380)))

    // ----------------------------------------------------------- desenho principal
    fun paint(g: Gfx, st: OverlayState, geom: BoardGeom, now: Long): PaintResult {
        if (st.paused) return PaintResult(OverlayShapes.EMPTY, false)
        observe(st, now)
        val rects = ArrayList<FloatArray>()
        val polys = ArrayList<FloatArray>()
        var animating = false
        val d = g.density
        val sq = geom.square
        val ts = style.textScale
        val en = anim.enabled
        val k = anim.intensity
        val margin = sq * 0.035f

        fun center(square: Int): Pair<Float, Float> {
            val col = if (geom.whiteAtBottom) Square.file(square) else 7 - Square.file(square)
            val row = if (geom.whiteAtBottom) 7 - Square.rank(square) else Square.rank(square)
            return Pair(geom.left + (col + 0.5f) * sq, geom.top + (row + 0.5f) * sq)
        }

        val advice = st.advice

        // ---- setas (a melhor por cima)
        val arrows = advice?.arrows.orEmpty()
        val arrowStyle = theme.arrowStyle
        val pulseOn = en && anim.arrowPulse
        for (arrow in arrows.reversed()) {
            val (x1, y1) = center(arrow.from)
            val (x2, y2) = center(arrow.to)
            val shape = ArrowShape.of(x1, y1, x2, y2, sq, arrow.rank == 0, style.arrowThickness)
            val p = prog(arrowStart + arrow.rank * 90L, now, 520)
            val baseColor = slot(when (arrow.rank) { 0 -> ColorSlot.ARROW_BEST; 1 -> ColorSlot.ARROW_SECOND; else -> ColorSlot.ARROW_THIRD })
            val fade = when {
                !en || anim.arrowEntrance == ArrowEntrance.NONE -> 1f
                anim.arrowEntrance == ArrowEntrance.FADE -> Easing.outCubic(p)
                else -> min(1f, p * 3f)
            }
            val pulse = if (pulseOn) 1f - 0.22f * k * Easing.breathe(now, 1500) else 1f
            val grow = if (en && anim.arrowEntrance == ArrowEntrance.GROW) p else 1f
            drawArrow(g, shape, ColorMath.scaleAlpha(baseColor, fade * pulse), arrowStyle, grow, now, pulseOn, sq)
            val glow = arrowStyle == ArrowStyle.GLOW
            polys += shape.maskPolygons(margin, shaftExtra = if (glow) sq * 0.11f else 0f, headExtra = if (glow) sq * 0.09f else sq * 0.012f)
            animating = animating || p < 1f || pulseOn
        }

        // ---- cantos: peça a mover / peça do bot capturável / nossa peça em perigo
        advice?.highlights?.forEach { s ->
            val p = prog(hintStart[s] ?: now, now, 350)
            val pulse = if (en && anim.opportunityPulse) 1f + 0.04f * k * Easing.breathe(now, 1000) else 1f
            val (cx, cy) = center(s)
            brackets(g, cx, cy, sq, ColorMath.scaleAlpha(slot(ColorSlot.PIECE_HINT), if (en) Easing.outCubic(p) else 1f), pulse, rects, margin)
            animating = animating || p < 1f || (en && anim.opportunityPulse)
        }
        advice?.opportunities?.forEach { s ->
            val p = prog(oppStart[s] ?: now, now, 350)
            val on = en && anim.opportunityPulse
            val scale = if (on) 1f + 0.05f * k * Easing.breathe(now, 1100) else 1f
            val alpha = (if (en) Easing.outCubic(p) else 1f) * (if (on) 0.7f + 0.3f * Easing.breathe(now, 1100) else 1f)
            val (cx, cy) = center(s)
            brackets(g, cx, cy, sq, ColorMath.scaleAlpha(slot(ColorSlot.OPPORTUNITY), alpha), scale, rects, margin)
            animating = animating || p < 1f || on
        }
        advice?.danger?.forEach { s ->
            val p = prog(dangerStart[s] ?: now, now, 480)
            val on = en && anim.dangerZoom
            // zoom-in com mola: começa grande e "cai" na casa com um pequeno quique
            var scale = if (on) 1f + 0.42f * k * (1f - Easing.outBack(p)) else 1f
            var alpha = 1f
            if (on && p >= 1f) {
                val b = Easing.breathe(now, 850)
                scale *= 1f + 0.05f * k * b
                alpha = 0.72f + 0.28f * b
            }
            val (cx, cy) = center(s)
            brackets(g, cx, cy, sq, ColorMath.scaleAlpha(slot(ColorSlot.DANGER), alpha), scale, rects, margin)
            animating = animating || on
        }

        // ---- selo de classificação do último lance
        st.lastReview?.let { r ->
            val cls = r.classification
            val p = prog(reviewStart, now, 520)
            val scale = if (en && anim.badgePop) max(0f, Easing.outBack(p)) else 1f
            val bad = cls == MoveClass.BLUNDER || cls == MoveClass.MISTAKE || cls == MoveClass.MISS
            val shake = if (en && anim.badgeShake && bad) Easing.shake(prog(reviewStart, now, 520), 3.5f) * 0.10f * sq * k else 0f
            val (dx, dy) = center(r.move.to)
            val r0 = sq * 0.20f
            val cx = dx + sq / 2 - r0 * 0.7f + shake
            val cy = dy - sq / 2 + r0 * 0.7f
            val radius = r0 * scale
            if (radius > 0.5f) {
                val color = col(theme.classColor(cls))
                g.fillCircle(cx, cy, radius, color)
                g.strokeCircle(cx, cy, radius, max(1f, d * 1.2f), col(ColorMath.withAlpha(ColorMath.WHITE, 0xB4)))
                val sym = cls.symbol
                val size = radius * (if (sym.length > 1) 0.95f else 1.2f) * ts.coerceAtMost(1.2f)
                g.text(sym, cx, cy + size * 0.36f, size, slot(ColorSlot.BADGE_TEXT))
                val ext = radius + max(1f, d * 1.2f) + margin
                rects += floatArrayOf(cx - ext, cy - ext, cx + ext, cy + ext)
            }
            animating = animating || p < 1f

            // faíscas para lances brilhantes/ótimos
            val good = cls == MoveClass.BRILLIANT || cls == MoveClass.GREAT
            if (en && anim.sparkles && good) {
                val sp = prog(reviewStart + 120, now, 900)
                if (sp < 1f) {
                    val dist = r0 * (1.2f + 1.7f * k * Easing.outCubic(sp))
                    val rad = sq * 0.11f * (1f - sp * 0.6f) * (0.6f + 0.4f * k)
                    val color = ColorMath.scaleAlpha(col(ColorMath.lighten(theme.classColor(cls), 0.45f)), 1f - sp)
                    for (i in 0 until 8) {
                        val ang = (i * 45.0 + 18.0 + sp * 40.0) * PI / 180.0
                        val sx = cx + (cos(ang) * dist).toFloat()
                        val sy = cy + (sin(ang) * dist).toFloat()
                        star(g, sx, sy, rad, color)
                        rects += floatArrayOf(sx - rad - margin, sy - rad - margin, sx + rad + margin, sy + rad + margin)
                    }
                    animating = true
                }
            }
        }

        // ---- barra de avaliação (acima do tabuleiro)
        if (showEvalBar && !evalTo.isNaN()) {
            val shown = shownEval(now)
            val h = 10 * d
            val barL = geom.left; val barR = geom.left + geom.size
            val barT = geom.top - h - 4 * d; val barB = geom.top - 4 * d
            val bottomSide = if (geom.whiteAtBottom) Side.WHITE else Side.BLACK
            val share = if (bottomSide == Side.WHITE) shown else 1f - shown
            val split = barL + (barR - barL) * share
            val whiteC = slot(ColorSlot.EVAL_WHITE); val blackC = slot(ColorSlot.EVAL_BLACK)
            g.fillRect(barL, barT, split, barB, if (bottomSide == Side.WHITE) whiteC else blackC)
            g.fillRect(split, barT, barR, barB, if (bottomSide == Side.WHITE) blackC else whiteC)
            // marca do equilíbrio (50%)
            g.fillRect((barL + barR) / 2 - d * 0.5f, barT, (barL + barR) / 2 + d * 0.5f, barB, col(ColorMath.withAlpha(ColorMath.WHITE, 0x70)))
            val label = (st.eval?.display() ?: "") + if (st.depth > 0) "  (d${st.depth})" else ""
            val size = 11 * d * ts
            val tw = g.textWidth(label, size) + 12 * d
            val cx = (barL + barR) / 2
            val tagB = barT; val tagT = barT - 16 * d * ts
            g.fillRoundRect(cx - tw / 2, tagT, cx + tw / 2, tagB, 6 * d, slot(ColorSlot.EVAL_TAG_BG))
            g.text(label, cx, tagB - 4 * d * ts, size, slot(ColorSlot.EVAL_TAG_TEXT))
            rects += floatArrayOf(barL - margin, tagT - margin, barR + margin, barB + margin)
            animating = animating || (en && anim.evalTween && prog(evalStart, now, 380) < 1f)
        }

        // ---- mensagem do treinador (abaixo do tabuleiro)
        msgText?.let { full ->
            val size = 13 * d * ts
            val padX = 8 * d
            val w = min(g.textWidth(full, size) + 2 * padX, geom.size)
            val boxH = 26 * d * ts
            val p = prog(msgStart, now, 260)
            val slideOn = en && anim.messageSlide
            val off = if (slideOn) (1f - Easing.outCubic(p)) * 12 * d else 0f
            val alpha = if (slideOn) Easing.outCubic(p) else 1f
            val l = geom.left + (geom.size - w) / 2
            val t = geom.top + geom.size + 6 * d + off
            g.fillRoundRect(l, t, l + w, t + boxH, 10 * d, ColorMath.scaleAlpha(slot(ColorSlot.MESSAGE_BG), alpha))
            var shown = full
            if (en && anim.typewriter) {
                val chars = ((now - msgStart) * anim.speed / 26f).toInt().coerceIn(0, full.length)
                shown = full.substring(0, chars)
                animating = animating || chars < full.length
            }
            val fitted = ellipsize(g, shown, size, w - 2 * padX)
            g.text(fitted, l + w / 2, t + boxH - 9 * d * ts, size, ColorMath.scaleAlpha(slot(ColorSlot.MESSAGE_TEXT), alpha))
            rects += floatArrayOf(l - margin, t - margin, l + w + margin, t + boxH + margin)
            animating = animating || (slideOn && p < 1f)
        }

        return PaintResult(OverlayShapes(rects, emptyList(), polys), animating)
    }

    // ----------------------------------------------------------- peças do desenho
    private fun ellipsize(g: Gfx, s: String, size: Float, maxW: Float): String {
        if (g.textWidth(s, size) <= maxW) return s
        var t = s
        while (t.length > 3 && g.textWidth("$t…", size) > maxW) t = t.dropLast(1)
        return "$t…"
    }

    private fun star(g: Gfx, cx: Float, cy: Float, r: Float, color: Int) {
        val xs = FloatArray(8); val ys = FloatArray(8)
        for (i in 0 until 8) {
            val rr = if (i % 2 == 0) r else r * 0.34f
            val a = (i * 45.0 - 90.0) * PI / 180.0
            xs[i] = cx + (cos(a) * rr).toFloat(); ys[i] = cy + (sin(a) * rr).toFloat()
        }
        g.polygon(xs, ys, color)
    }

    /** Cantos em "L" — ficam longe do centro da casa, onde está a peça. */
    private fun brackets(g: Gfx, cx: Float, cy: Float, sq: Float, color: Int, scale: Float, out: MutableList<FloatArray>, margin: Float) {
        val half = sq / 2 * scale
        val len = sq * 0.21f * scale
        val t = sq * 0.07f * scale
        for (left in booleanArrayOf(true, false)) for (top in booleanArrayOf(true, false)) {
            val x = if (left) cx - half else cx + half
            val y = if (top) cy - half else cy + half
            val ix = if (left) 1f else -1f
            val iy = if (top) 1f else -1f
            val hl = min(x, x + ix * len); val hr = max(x, x + ix * len)
            val ht = min(y, y + iy * t); val hb = max(y, y + iy * t)
            val vl = min(x, x + ix * t); val vr = max(x, x + ix * t)
            val vt = min(y, y + iy * len); val vb = max(y, y + iy * len)
            g.fillRect(hl, ht, hr, hb, color)
            g.fillRect(vl, vt, vr, vb, color)
            out += rect(hl, ht, hr, hb, margin)
            out += rect(vl, vt, vr, vb, margin)
        }
    }

    private fun drawArrow(g: Gfx, s: ArrowShape, color: Int, style: ArrowStyle, grow: Float, now: Long, marching: Boolean, sq: Float) {
        val dx = s.baseX - s.startX
        val dy = s.baseY - s.startY
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val ux = dx / len; val uy = dy / len
        val shaftFrac = Easing.outCubic(min(1f, grow / 0.8f))
        val L = len * shaftFrac
        val ex = s.startX + ux * L; val ey = s.startY + uy * L
        val w = s.shaftWidth
        when (style) {
            ArrowStyle.SOLID -> g.line(s.startX, s.startY, ex, ey, w, color)
            ArrowStyle.GLOW -> {
                g.line(s.startX, s.startY, ex, ey, w * 2.9f, ColorMath.scaleAlpha(color, 0.16f))
                g.line(s.startX, s.startY, ex, ey, w * 1.9f, ColorMath.scaleAlpha(color, 0.28f))
                g.line(s.startX, s.startY, ex, ey, w, color)
            }
            ArrowStyle.COMET -> {
                val n = 14
                val px = -uy; val py = ux
                for (i in 0 until n) {
                    val t0 = i / n.toFloat(); val t1 = (i + 1) / n.toFloat()
                    val w0 = w * (0.30f + 0.70f * t0) / 2; val w1 = w * (0.30f + 0.70f * t1) / 2
                    val ax = s.startX + ux * L * t0; val ay = s.startY + uy * L * t0
                    val bx = s.startX + ux * L * t1; val by = s.startY + uy * L * t1
                    g.polygon(
                        floatArrayOf(ax + px * w0, bx + px * w1, bx - px * w1, ax - px * w0),
                        floatArrayOf(ay + py * w0, by + py * w1, by - py * w1, ay - py * w0),
                        ColorMath.scaleAlpha(color, 0.10f + 0.90f * t1),
                    )
                }
            }
            ArrowStyle.DASHED -> {
                val dash = w * 2.4f; val gap = w * 1.5f; val period = dash + gap
                val off = if (marching) (now * 0.035f * anim.speed) % period else 0f
                var pos = -off
                while (pos < L) {
                    val a = max(0f, pos); val b = min(L, pos + dash)
                    if (b > a) g.line(s.startX + ux * a, s.startY + uy * a, s.startX + ux * b, s.startY + uy * b, w * 1.15f, color)
                    pos += period
                }
            }
        }
        // ponta: aparece no fim do crescimento, com mola
        val hs = if (grow < 0.7f) 0f else Easing.outBack((grow - 0.7f) / 0.3f)
        if (hs <= 0.01f) return
        val tipX = s.baseX + (s.tipX - s.baseX) * hs
        val tipY = s.baseY + (s.tipY - s.baseY) * hs
        val hw = s.headHalfWidth * hs
        val px = -uy * hw; val py = ux * hw
        if (style == ArrowStyle.GLOW) {
            val gx = (tipX + s.baseX) / 2; val gy = (tipY + s.baseY) / 2
            fun grown(x: Float, f: Float, c: Float) = c + (x - c) * f
            g.polygon(
                floatArrayOf(grown(tipX, 1.45f, gx), grown(s.baseX + px, 1.45f, gx), grown(s.baseX - px, 1.45f, gx)),
                floatArrayOf(grown(tipY, 1.45f, gy), grown(s.baseY + py, 1.45f, gy), grown(s.baseY - py, 1.45f, gy)),
                ColorMath.scaleAlpha(color, 0.22f),
            )
        }
        g.polygon(floatArrayOf(tipX, s.baseX + px, s.baseX - px), floatArrayOf(tipY, s.baseY + py, s.baseY - py), color)
    }
}
