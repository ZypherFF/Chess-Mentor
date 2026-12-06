package dev.chessmentor.core.style

import dev.chessmentor.core.review.MoveClass

/** Cada cor que o jogador pode personalizar. */
enum class ColorSlot(val group: String, val label: String) {
    ARROW_BEST("Setas", "Melhor lance"),
    ARROW_SECOND("Setas", "2º melhor lance"),
    ARROW_THIRD("Setas", "3º melhor lance"),
    EVAL_WHITE("Barra de avaliação", "Lado das brancas"),
    EVAL_BLACK("Barra de avaliação", "Lado das pretas"),
    EVAL_TAG_BG("Barra de avaliação", "Fundo do número"),
    EVAL_TAG_TEXT("Barra de avaliação", "Texto do número"),
    MESSAGE_BG("Barra de mensagens", "Fundo"),
    MESSAGE_TEXT("Barra de mensagens", "Texto"),
    DANGER("Alertas", "Peça em perigo"),
    OPPORTUNITY("Alertas", "Peça do bot capturável"),
    PIECE_HINT("Alertas", "Peça a mover (dica)"),
    BADGE_TEXT("Selos de lance", "Símbolo"),
    BUBBLE_BG("Botão ♞", "Fundo"),
    BUBBLE_ICON("Botão ♞", "Ícone"),
    DRAWER_BG("Gaveta de opções", "Fundo"),
    DRAWER_TEXT("Gaveta de opções", "Texto"),
    DRAWER_MUTED("Gaveta de opções", "Texto secundário"),
    DRAWER_ACCENT("Gaveta de opções", "Destaque"),
    DRAWER_BUTTON("Gaveta de opções", "Botões"),
}

enum class ArrowStyle(val label: String) {
    SOLID("Sólida"),
    COMET("Cometa"),
    GLOW("Brilho"),
    DASHED("Tracejada"),
}

/** Como os selos de classificação (Brilhante … Capivarada) são coloridos. */
enum class BadgePalette(val label: String) {
    CLASSIC("Clássica"),
    NEON("Neon"),
    PASTEL("Pastel"),
    MONO("Monocromática"),
}

data class Theme(
    val id: String,
    val name: String,
    val emoji: String,
    val colors: Map<ColorSlot, Int>,
    val arrowStyle: ArrowStyle = ArrowStyle.SOLID,
    val badgePalette: BadgePalette = BadgePalette.CLASSIC,
) {
    fun color(slot: ColorSlot): Int = colors[slot] ?: ThemePresets.CLASSIC.colors.getValue(slot)

    fun withColors(overrides: Map<ColorSlot, Int>): Theme =
        if (overrides.isEmpty()) this else copy(colors = colors + overrides)

    /** Cor do selo de uma classificação, conforme a paleta do tema. */
    fun classColor(cls: MoveClass): Int {
        val base = cls.argb.toInt()
        return when (badgePalette) {
            BadgePalette.CLASSIC -> base
            BadgePalette.NEON -> ColorMath.tune(base, 1.15f, 1.15f)
            BadgePalette.PASTEL -> ColorMath.lighten(ColorMath.tune(base, 0.75f, 1f), 0.25f)
            BadgePalette.MONO -> {
                // Bom → claro, ruim → escuro; erros graves mantêm um toque de vermelho para não se perderem.
                val g = ColorMath.gray(ColorMath.tune(base, 1f, 1f))
                if (cls == MoveClass.BLUNDER || cls == MoveClass.MISTAKE || cls == MoveClass.MISS) ColorMath.mix(g, 0xFFE5484D.toInt(), 0.7f) else g
            }
        }
    }
}

object ThemePresets {
    /** Monta todos os 20 slots a partir de uma paleta enxuta, mantendo os temas consistentes. */
    private fun build(
        id: String, name: String, emoji: String,
        bg: Int, surface: Int, text: Int, muted: Int,
        accent: Int, second: Int, third: Int,
        danger: Int, opportunity: Int,
        evalLight: Int = 0xFFF0F0F0.toInt(), evalDark: Int = 0xFF282828.toInt(),
        arrowStyle: ArrowStyle = ArrowStyle.SOLID,
        palette: BadgePalette = BadgePalette.CLASSIC,
        messageBg: Int = ColorMath.withAlpha(bg, 0xDD),
        messageText: Int = text,
    ): Theme {
        val colors = mapOf(
            ColorSlot.ARROW_BEST to ColorMath.withAlpha(accent, 0xD2),
            ColorSlot.ARROW_SECOND to ColorMath.withAlpha(second, 0xBE),
            ColorSlot.ARROW_THIRD to ColorMath.withAlpha(third, 0xB4),
            ColorSlot.EVAL_WHITE to evalLight,
            ColorSlot.EVAL_BLACK to evalDark,
            ColorSlot.EVAL_TAG_BG to ColorMath.withAlpha(bg, 0xCC),
            ColorSlot.EVAL_TAG_TEXT to text,
            ColorSlot.MESSAGE_BG to messageBg,
            ColorSlot.MESSAGE_TEXT to messageText,
            ColorSlot.DANGER to ColorMath.withAlpha(danger, 0xF0),
            ColorSlot.OPPORTUNITY to ColorMath.withAlpha(opportunity, 0xF0),
            ColorSlot.PIECE_HINT to ColorMath.withAlpha(second, 0xE6),
            ColorSlot.BADGE_TEXT to ColorMath.WHITE,
            ColorSlot.BUBBLE_BG to ColorMath.withAlpha(accent, 0xFF),
            ColorSlot.BUBBLE_ICON to ColorMath.readableOn(accent),
            ColorSlot.DRAWER_BG to ColorMath.withAlpha(bg, 0xF0),
            ColorSlot.DRAWER_TEXT to text,
            ColorSlot.DRAWER_MUTED to muted,
            ColorSlot.DRAWER_ACCENT to accent,
            ColorSlot.DRAWER_BUTTON to surface,
        )
        return Theme(id, name, emoji, colors, arrowStyle, palette)
    }

    private fun c(hex: Long) = (0xFF000000L or hex).toInt()

    val CLASSIC = build(
        "classic", "Chess.com", "♟️",
        bg = c(0x262421), surface = c(0x454340), text = ColorMath.WHITE, muted = c(0xA09D98),
        accent = c(0x1EAA50), second = c(0x3C82DC), third = c(0xE6A028),
        danger = c(0xFA412D), opportunity = c(0x46C85A),
    )
    val MIDNIGHT = build(
        "midnight", "Meia-noite", "🌌",
        bg = c(0x0F1224), surface = c(0x232846), text = c(0xE8EAFF), muted = c(0x8C92C4),
        accent = c(0x7C83FF), second = c(0x4FD1C5), third = c(0xB794F4),
        danger = c(0xFF5C7A), opportunity = c(0x4FD1C5),
        arrowStyle = ArrowStyle.COMET, evalLight = c(0xDDE1FF), evalDark = c(0x1B1F3B),
    )
    val NEON = build(
        "neon", "Neon Cyber", "⚡",
        bg = c(0x07030F), surface = c(0x2A1245), text = c(0xF4E9FF), muted = c(0xA78BCB),
        accent = c(0xFF2BD6), second = c(0x00F0FF), third = c(0xFFE600),
        danger = c(0xFF3355), opportunity = c(0x39FF14),
        arrowStyle = ArrowStyle.GLOW, palette = BadgePalette.NEON, evalLight = c(0x00F0FF), evalDark = c(0x2A0A3D),
    )
    val FOREST = build(
        "forest", "Floresta", "🌲",
        bg = c(0x1B2A1F), surface = c(0x344A38), text = c(0xEAF3E4), muted = c(0x9DB4A0),
        accent = c(0x8BC34A), second = c(0xBCA38F), third = c(0xFFB74D),
        danger = c(0xE57373), opportunity = c(0xAED581),
        evalLight = c(0xEAF3E4), evalDark = c(0x1F3324),
    )
    val SUNSET = build(
        "sunset", "Pôr do sol", "🌅",
        bg = c(0x2B1426), surface = c(0x4A2740), text = c(0xFFEDE3), muted = c(0xC79BA8),
        accent = c(0xFF7A59), second = c(0xFFB86B), third = c(0xFF4D8D),
        danger = c(0xFF3B5C), opportunity = c(0xFFD166),
        arrowStyle = ArrowStyle.COMET, palette = BadgePalette.PASTEL, evalLight = c(0xFFE0C2), evalDark = c(0x3A1530),
    )
    val ICE = build(
        "ice", "Gelo", "🧊",
        bg = c(0x0F1C26), surface = c(0x1F3647), text = c(0xE6F7FF), muted = c(0x8FB3C7),
        accent = c(0x7FDBFF), second = c(0xB2EBF2), third = c(0x90CAF9),
        danger = c(0xFF8A80), opportunity = c(0x80FFEA),
        arrowStyle = ArrowStyle.GLOW, palette = BadgePalette.PASTEL, evalLight = c(0xF2FBFF), evalDark = c(0x12303F),
    )
    val CONTRAST = build(
        "contrast", "Alto contraste", "◐",
        bg = c(0x000000), surface = c(0x2B2B2B), text = ColorMath.WHITE, muted = c(0xCCCCCC),
        accent = c(0xFFD600), second = c(0x00E5FF), third = c(0xFF6D00),
        danger = c(0xFF1744), opportunity = c(0x00E676),
        evalLight = ColorMath.WHITE, evalDark = c(0x000000),
        messageBg = ColorMath.withAlpha(c(0x000000), 0xF2),
    )
    val PAPER = build(
        "paper", "Papel", "📜",
        bg = c(0xF5F1E6), surface = c(0xE3DCC8), text = c(0x2B2B2B), muted = c(0x6B665A),
        accent = c(0x3E7C59), second = c(0x2F6690), third = c(0xC77D2E),
        danger = c(0xC0392B), opportunity = c(0x2E8B57),
        arrowStyle = ArrowStyle.DASHED, palette = BadgePalette.PASTEL,
        evalLight = c(0xFFFDF5), evalDark = c(0x3A3A3A),
        messageBg = ColorMath.withAlpha(c(0xF5F1E6), 0xEE),
    )
    val SAKURA = build(
        "sakura", "Sakura", "🌸",
        bg = c(0x2A1A22), surface = c(0x48303B), text = c(0xFFEAF1), muted = c(0xCDA3B4),
        accent = c(0xFF9EB5), second = c(0xBDE0FE), third = c(0xCDB4DB),
        danger = c(0xFF5D8F), opportunity = c(0xA8E6CF),
        arrowStyle = ArrowStyle.COMET, palette = BadgePalette.PASTEL, evalLight = c(0xFFE5EC), evalDark = c(0x3A2430),
    )
    val INK = build(
        "ink", "Tinta", "🖋️",
        bg = c(0x111111), surface = c(0x2A2A2A), text = c(0xF2F2F2), muted = c(0x9A9A9A),
        accent = c(0xEEEEEE), second = c(0x9E9E9E), third = c(0x6E6E6E),
        danger = c(0xFF4D4D), opportunity = c(0xDDDDDD),
        arrowStyle = ArrowStyle.DASHED, palette = BadgePalette.MONO, evalLight = c(0xF2F2F2), evalDark = c(0x1A1A1A),
    )
    val LAVA = build(
        "lava", "Lava", "🌋",
        bg = c(0x1A0A0A), surface = c(0x3D1A14), text = c(0xFFEDE6), muted = c(0xC49A8E),
        accent = c(0xFF5722), second = c(0xFFC107), third = c(0xFF8A65),
        danger = c(0xFF1744), opportunity = c(0xFFEE58),
        arrowStyle = ArrowStyle.GLOW, palette = BadgePalette.NEON, evalLight = c(0xFFE0B2), evalDark = c(0x2A0F0A),
    )

    val ALL: List<Theme> = listOf(CLASSIC, MIDNIGHT, NEON, FOREST, SUNSET, ICE, CONTRAST, PAPER, SAKURA, INK, LAVA)

    fun byId(id: String): Theme = ALL.firstOrNull { it.id == id } ?: CLASSIC
}
