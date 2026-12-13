package dev.chessmentor.core.style

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** Easing curves. All take t in 0-1 and, except back/elastic, return 0-1. */
object Easing {
    fun clamp01(t: Float) = if (t < 0f) 0f else if (t > 1f) 1f else t
    fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    fun outCubic(t: Float): Float { val x = 1f - clamp01(t); return 1f - x * x * x }
    fun inOutCubic(t: Float): Float {
        val x = clamp01(t)
        return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
    }

    /** Overshoots 1 and settles (spring): starts at 0, ends at 1. */
    fun outBack(t: Float, overshoot: Float = 1.70158f): Float {
        val x = clamp01(t) - 1f
        return 1f + (overshoot + 1f) * x * x * x + overshoot * x * x
    }

    fun outElastic(t: Float): Float {
        val x = clamp01(t)
        if (x == 0f || x == 1f) return x
        return (2.0.pow(-10.0 * x) * sin((x * 10.0 - 0.75) * (2.0 * PI / 3.0)) + 1.0).toFloat()
    }

    /** Damped oscillation between -1 and 1 ending at 0 (error shake). */
    fun shake(t: Float, cycles: Float = 3f): Float {
        val x = clamp01(t)
        return (sin(x * cycles * 2.0 * PI) * (1f - x)).toFloat()
    }

    /** 0-1 breathing with period [periodMs]. */
    fun breathe(nowMs: Long, periodMs: Long): Float =
        (0.5 + 0.5 * sin(nowMs.toDouble() / periodMs * 2.0 * PI)).toFloat()
}
