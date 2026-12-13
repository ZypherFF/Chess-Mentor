package dev.chessmentor.core.style

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Colors as ARGB Ints (Android's format), without depending on Android. */
object ColorMath {
    const val WHITE = -1                    // 0xFFFFFFFF
    const val BLACK = 0xFF000000.toInt()

    fun alpha(c: Int) = (c ushr 24) and 0xFF
    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF

    fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    fun withAlpha(c: Int, a: Int) = argb(a, red(c), green(c), blue(c))
    fun scaleAlpha(c: Int, f: Float) = withAlpha(c, (alpha(c) * f).roundToInt())

    fun toHex(c: Int): String = String.format("%08X", c)

    /** Accepts "#RRGGBB", "RRGGBB", "#AARRGGBB" and "AARRGGBB". */
    fun parseHex(text: String): Int? {
        val t = text.trim().removePrefix("#")
        return when (t.length) {
            6 -> t.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
            8 -> t.toLongOrNull(16)?.toInt()
            else -> null
        }
    }

    /** [h] in degrees (0-360), [s] and [v] in 0-1. */
    fun toHsv(c: Int): FloatArray {
        val r = red(c) / 255f; val g = green(c) / 255f; val b = blue(c) / 255f
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b)); val d = mx - mn
        val h = when {
            d == 0f -> 0f
            mx == r -> 60f * (((g - b) / d) % 6f)
            mx == g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }.let { if (it < 0f) it + 360f else it }
        return floatArrayOf(h, if (mx == 0f) 0f else d / mx, mx)
    }

    fun fromHsv(h: Float, s: Float, v: Float, a: Int = 255): Int {
        val hh = ((h % 360f) + 360f) % 360f
        val ss = s.coerceIn(0f, 1f); val vv = v.coerceIn(0f, 1f)
        val c = vv * ss
        val x = c * (1f - kotlin.math.abs((hh / 60f) % 2f - 1f))
        val m = vv - c
        val (r, g, b) = when ((hh / 60f).toInt()) {
            0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
        }
        return argb(a, ((r + m) * 255).roundToInt(), ((g + m) * 255).roundToInt(), ((b + m) * 255).roundToInt())
    }

    /** Relative luminance (WCAG) of an opaque color. */
    fun luminance(c: Int): Double {
        fun ch(v: Int): Double { val s = v / 255.0; return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * ch(red(c)) + 0.7152 * ch(green(c)) + 0.0722 * ch(blue(c))
    }

    /** [fg], with its alpha, composited over an opaque [bg]. */
    fun flatten(fg: Int, bg: Int): Int {
        val a = alpha(fg) / 255f
        fun m(f: Int, b: Int) = (f * a + b * (1 - a)).roundToInt()
        return argb(255, m(red(fg), red(bg)), m(green(fg), green(bg)), m(blue(fg), blue(bg)))
    }

    /** WCAG contrast ratio (1-21) between two opaque colors. */
    fun contrast(a: Int, b: Int): Double {
        val l1 = luminance(a); val l2 = luminance(b)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    /** White or near-black, whichever reads better on [bg]. */
    fun readableOn(bg: Int): Int {
        val opaque = flatten(bg, BLACK)
        val dark = 0xFF14130F.toInt()
        return if (contrast(WHITE, opaque) >= contrast(dark, opaque)) WHITE else dark
    }

    fun mix(a: Int, b: Int, t: Float): Int {
        fun m(x: Int, y: Int) = (x + (y - x) * t).roundToInt()
        return argb(m(alpha(a), alpha(b)), m(red(a), red(b)), m(green(a), green(b)), m(blue(a), blue(b)))
    }

    fun lighten(c: Int, t: Float) = mix(c, withAlpha(WHITE, alpha(c)), t)
    fun darken(c: Int, t: Float) = mix(c, withAlpha(BLACK, alpha(c)), t)

    /** Scales saturation and value (for the "neon" and "pastel" styles). */
    fun tune(c: Int, satFactor: Float, valFactor: Float): Int {
        val hsv = toHsv(c)
        return fromHsv(hsv[0], hsv[1] * satFactor, hsv[2] * valFactor, alpha(c))
    }

    fun gray(c: Int): Int {
        val l = (0.299 * red(c) + 0.587 * green(c) + 0.114 * blue(c)).roundToInt()
        return argb(alpha(c), l, l, l)
    }
}
