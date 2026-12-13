package dev.chessmentor.core.style

import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.i18n.Tr
import java.util.Locale

enum class ArrowEntrance(private val tr: Tr) {
    NONE(L.tr("Appears instantly", "Aparece direto", "Aparece directo")),
    FADE(L.tr("Soft fade-in", "Surge suave", "Surge suave")),
    GROW(L.tr("Grows from the piece", "Cresce da peça", "Crece desde la pieza"));

    val label: String get() = tr.get()
}

data class AnimationConfig(
    /** Master switch: when off, everything is static. */
    val enabled: Boolean = true,
    /** 0.5 (slow) to 2 (fast). */
    val speed: Float = 1f,
    /** Effect amplitude: zoom, shake, glow. */
    val intensity: Float = 1f,
    val arrowEntrance: ArrowEntrance = ArrowEntrance.GROW,
    /** Arrows breathe and dashes march. Keeps the overlay redrawing at ~30 fps. */
    val arrowPulse: Boolean = true,
    /** Hanging piece: corners spring in, then pulse. */
    val dangerZoom: Boolean = true,
    val opportunityPulse: Boolean = true,
    /** The move badge pops with a spring. */
    val badgePop: Boolean = true,
    /** Mistakes and blunders shake the badge. */
    val badgeShake: Boolean = true,
    /** Brilliant and Great emit sparks. */
    val sparkles: Boolean = true,
    /** The evaluation bar slides to the new value. */
    val evalTween: Boolean = true,
    val messageSlide: Boolean = true,
    /** The coach message is typed letter by letter. */
    val typewriter: Boolean = false,
    /** The ♞ button emits a soft ripple. */
    val bubbleBreath: Boolean = true,
    /** The drawer slides smoothly. */
    val drawerSlide: Boolean = true,
)

/** The whole app look: theme, color and shape overrides, and animations. */
data class StyleSettings(
    val themeId: String = "classic",
    /** Colors overriding the theme. */
    val overrides: Map<ColorSlot, Int> = emptyMap(),
    /** null = follow the theme. */
    val arrowStyle: ArrowStyle? = null,
    val badgePalette: BadgePalette? = null,
    /** 0.7-1.3. */
    val arrowThickness: Float = 1f,
    /** Overall opacity of the marks on the board (0.4-1). */
    val overlayOpacity: Float = 1f,
    /** Text size (0.8-1.4). */
    val textScale: Float = 1f,
    val anim: AnimationConfig = AnimationConfig(),
) {
    val baseTheme: Theme get() = ThemePresets.byId(themeId)

    /** Final theme with color and style overrides applied. */
    val theme: Theme
        get() = baseTheme.withColors(overrides).let {
            it.copy(arrowStyle = arrowStyle ?: it.arrowStyle, badgePalette = badgePalette ?: it.badgePalette)
        }

    fun color(slot: ColorSlot): Int = theme.color(slot)

    /** Selects a preset: drops color and style customizations, keeps animations. */
    fun withTheme(id: String) = copy(themeId = id, overrides = emptyMap(), arrowStyle = null, badgePalette = null)

    fun withColor(slot: ColorSlot, color: Int) = copy(overrides = overrides + (slot to color))
    fun resetColor(slot: ColorSlot) = copy(overrides = overrides - slot)

    val customized: Boolean get() = overrides.isNotEmpty() || arrowStyle != null || badgePalette != null

    /** Short shareable code for colors, styles and animations. */
    fun encode(): String {
        val p = mutableListOf("CM1", "t=$themeId")
        arrowStyle?.let { p += "as=${it.name}" }
        badgePalette?.let { p += "bp=${it.name}" }
        p += "th=${f(arrowThickness)}"; p += "op=${f(overlayOpacity)}"; p += "ts=${f(textScale)}"
        for ((slot, c) in overrides) p += "c.${slot.name}=${ColorMath.toHex(c)}"
        val a = anim
        p += "a.en=${b(a.enabled)}"; p += "a.sp=${f(a.speed)}"; p += "a.in=${f(a.intensity)}"
        p += "a.ae=${a.arrowEntrance.name}"; p += "a.ap=${b(a.arrowPulse)}"; p += "a.dz=${b(a.dangerZoom)}"
        p += "a.op=${b(a.opportunityPulse)}"; p += "a.bp=${b(a.badgePop)}"; p += "a.bs=${b(a.badgeShake)}"
        p += "a.sk=${b(a.sparkles)}"; p += "a.et=${b(a.evalTween)}"; p += "a.ms=${b(a.messageSlide)}"
        p += "a.tw=${b(a.typewriter)}"; p += "a.bb=${b(a.bubbleBreath)}"; p += "a.ds=${b(a.drawerSlide)}"
        return p.joinToString("|")
    }

    companion object {
        private inline fun <reified E : Enum<E>> enumOf(name: String?): E? =
            name?.let { n -> enumValues<E>().firstOrNull { it.name == n } }

        private fun f(x: Float) = String.format(Locale.US, "%.2f", x)
        private fun b(x: Boolean) = if (x) "1" else "0"

        /** Reads a code produced by [encode]. Unknown or invalid fields are ignored. */
        fun decode(code: String): StyleSettings? {
            val parts = code.trim().split('|')
            if (parts.firstOrNull() != "CM1") return null
            val kv = parts.drop(1).mapNotNull { p -> p.indexOf('=').takeIf { it > 0 }?.let { p.substring(0, it) to p.substring(it + 1) } }.toMap()
            val base = StyleSettings()
            val a = AnimationConfig()
            fun bool(k: String, d: Boolean) = kv[k]?.let { it == "1" } ?: d
            fun flt(k: String, d: Float, lo: Float, hi: Float) = kv[k]?.toFloatOrNull()?.coerceIn(lo, hi) ?: d
            val overrides = kv.mapNotNull { (k, v) ->
                if (!k.startsWith("c.")) return@mapNotNull null
                val slot = ColorSlot.entries.firstOrNull { it.name == k.removePrefix("c.") } ?: return@mapNotNull null
                val color = ColorMath.parseHex(v) ?: return@mapNotNull null
                slot to color
            }.toMap()
            return StyleSettings(
                themeId = kv["t"]?.takeIf { id -> ThemePresets.ALL.any { it.id == id } } ?: base.themeId,
                overrides = overrides,
                arrowStyle = enumOf<ArrowStyle>(kv["as"]),
                badgePalette = enumOf<BadgePalette>(kv["bp"]),
                arrowThickness = flt("th", 1f, 0.7f, 1.3f),
                overlayOpacity = flt("op", 1f, 0.4f, 1f),
                textScale = flt("ts", 1f, 0.8f, 1.4f),
                anim = AnimationConfig(
                    enabled = bool("a.en", a.enabled), speed = flt("a.sp", a.speed, 0.5f, 2f),
                    intensity = flt("a.in", a.intensity, 0.3f, 1.6f),
                    arrowEntrance = enumOf<ArrowEntrance>(kv["a.ae"]) ?: a.arrowEntrance,
                    arrowPulse = bool("a.ap", a.arrowPulse), dangerZoom = bool("a.dz", a.dangerZoom),
                    opportunityPulse = bool("a.op", a.opportunityPulse), badgePop = bool("a.bp", a.badgePop),
                    badgeShake = bool("a.bs", a.badgeShake), sparkles = bool("a.sk", a.sparkles),
                    evalTween = bool("a.et", a.evalTween), messageSlide = bool("a.ms", a.messageSlide),
                    typewriter = bool("a.tw", a.typewriter), bubbleBreath = bool("a.bb", a.bubbleBreath),
                    drawerSlide = bool("a.ds", a.drawerSlide),
                ),
            )
        }
    }
}
