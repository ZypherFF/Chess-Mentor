package dev.chessmentor.core

import dev.chessmentor.core.review.MoveClass
import dev.chessmentor.core.style.AnimationConfig
import dev.chessmentor.core.style.ArrowEntrance
import dev.chessmentor.core.style.ArrowStyle
import dev.chessmentor.core.style.BadgePalette
import dev.chessmentor.core.style.ColorMath
import dev.chessmentor.core.style.ColorSlot
import dev.chessmentor.core.style.Easing
import dev.chessmentor.core.style.StyleSettings
import dev.chessmentor.core.style.ThemePresets
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StyleTest {
    @Test fun hexAndHsvRoundTrip() {
        assertEquals(0xFF1EAA50.toInt(), ColorMath.parseHex("#1EAA50"))
        assertEquals(0x801EAA50.toInt(), ColorMath.parseHex("801eaa50"))
        assertNull(ColorMath.parseHex("xyz"))
        assertEquals("FF1EAA50", ColorMath.toHex(0xFF1EAA50.toInt()))
        for (c in listOf(0xFFFA412D, 0xFF3C82DC, 0xFFE6A028, 0xFF808080, 0xFF000000, 0xFFFFFFFF)) {
            val hsv = ColorMath.toHsv(c.toInt())
            val back = ColorMath.fromHsv(hsv[0], hsv[1], hsv[2])
            for (sh in intArrayOf(16, 8, 0)) assertTrue(Math.abs(((back shr sh) and 255) - ((c.toInt() shr sh) and 255)) <= 1, "cor ${ColorMath.toHex(c.toInt())}")
        }
        assertTrue(ColorMath.contrast(ColorMath.WHITE, ColorMath.BLACK) > 20)
    }

    @Test fun easingEndpoints() {
        for (f in listOf(Easing::outCubic, Easing::inOutCubic, { t: Float -> Easing.outBack(t) }, Easing::outElastic)) {
            assertEquals(0f, f(0f), 1e-4f); assertEquals(1f, f(1f), 1e-4f)
        }
        assertTrue((0..100).any { Easing.outBack(it / 100f) > 1.02f }, "outBack deve passar de 1 (mola)")
        assertEquals(0f, Easing.shake(1f), 1e-4f)
        assertTrue((0..100).all { Easing.outCubic(it / 100f) in 0f..1f })
    }

    @Test fun everyPresetIsCompleteAndReadable() {
        assertTrue(ThemePresets.ALL.size >= 10)
        assertEquals(ThemePresets.ALL.size, ThemePresets.ALL.map { it.id }.toSet().size)
        for (t in ThemePresets.ALL) {
            assertEquals(ColorSlot.entries.toSet(), t.colors.keys, t.id)
            val drawerBg = ColorMath.flatten(t.color(ColorSlot.DRAWER_BG), ColorMath.BLACK)
            assertTrue(ColorMath.contrast(t.color(ColorSlot.DRAWER_TEXT), drawerBg) >= 7.0, "${t.id}: texto da gaveta")
            assertTrue(ColorMath.contrast(t.color(ColorSlot.DRAWER_MUTED), drawerBg) >= 3.0, "${t.id}: texto secundário")
            // A mensagem aparece sobre o tabuleiro (verde/creme): considera o pior caso de fundo.
            for (board in listOf(0xFF779556.toInt(), 0xFFEBECD0.toInt())) {
                val msgBg = ColorMath.flatten(t.color(ColorSlot.MESSAGE_BG), board)
                assertTrue(ColorMath.contrast(t.color(ColorSlot.MESSAGE_TEXT), msgBg) >= 4.5, "${t.id}: texto da mensagem sobre ${ColorMath.toHex(board)}")
            }
            assertTrue(ColorMath.contrast(t.color(ColorSlot.BUBBLE_ICON), t.color(ColorSlot.BUBBLE_BG)) >= 4.5, "${t.id}: ícone do botão")
            assertNotEquals(t.color(ColorSlot.DANGER) and 0xFFFFFF, t.color(ColorSlot.OPPORTUNITY) and 0xFFFFFF, "${t.id}: perigo ≠ oportunidade")
            val arrows = listOf(ColorSlot.ARROW_BEST, ColorSlot.ARROW_SECOND, ColorSlot.ARROW_THIRD).map { t.color(it) and 0xFFFFFF }
            assertEquals(3, arrows.toSet().size, "${t.id}: setas distintas")
        }
    }

    @Test fun badgePalettesKeepClassesDistinct() {
        for (p in BadgePalette.entries) {
            val t = ThemePresets.CLASSIC.copy(badgePalette = p)
            val cols = listOf(MoveClass.BRILLIANT, MoveClass.BEST, MoveClass.INACCURACY, MoveClass.BLUNDER).map { t.classColor(it) }
            assertEquals(4, cols.toSet().size, p.name)
        }
        val mono = ThemePresets.CLASSIC.copy(badgePalette = BadgePalette.MONO)
        assertNotEquals(mono.classColor(MoveClass.BLUNDER), mono.classColor(MoveClass.GOOD))
    }

    @Test fun themeSelectionAndOverrides() {
        val s = StyleSettings().withTheme("neon")
        assertEquals(ArrowStyle.GLOW, s.theme.arrowStyle)
        val custom = s.withColor(ColorSlot.MESSAGE_TEXT, 0xFFFF00FF.toInt()).copy(arrowStyle = ArrowStyle.DASHED)
        assertEquals(0xFFFF00FF.toInt(), custom.color(ColorSlot.MESSAGE_TEXT))
        assertEquals(ArrowStyle.DASHED, custom.theme.arrowStyle)
        assertTrue(custom.customized)
        // Trocar de tema descarta as personalizações, mas mantém as animações.
        val back = custom.copy(anim = AnimationConfig(speed = 1.5f)).withTheme("ice")
        assertTrue(!back.customized)
        assertEquals(1.5f, back.anim.speed)
        assertEquals(ThemePresets.CLASSIC, StyleSettings(themeId = "inexistente").baseTheme)
    }

    @Test fun shareCodeRoundTripAndTolerance() {
        val s = StyleSettings(
            themeId = "midnight", arrowStyle = ArrowStyle.COMET, badgePalette = BadgePalette.NEON,
            arrowThickness = 1.2f, overlayOpacity = 0.8f, textScale = 1.1f,
            anim = AnimationConfig(enabled = true, speed = 1.5f, intensity = 0.7f, arrowEntrance = ArrowEntrance.FADE,
                typewriter = true, sparkles = false, drawerSlide = false),
        ).withColor(ColorSlot.ARROW_BEST, 0xCC00FFAA.toInt()).withColor(ColorSlot.DRAWER_BG, 0xF0123456.toInt())
        val code = s.encode()
        assertTrue(code.startsWith("CM1|") && !code.contains('\n'))
        assertEquals(s, StyleSettings.decode(code))
        // lixo, versão errada e campos desconhecidos/ inválidos
        assertNull(StyleSettings.decode("qualquer coisa"))
        assertNull(StyleSettings.decode("CM9|t=neon"))
        val tolerant = assertNotNull(StyleSettings.decode("CM1|t=nao-existe|futuro=1|c.FOO=FFFFFFFF|c.ARROW_BEST=zzz|th=99|a.sp=abc"))
        assertEquals("classic", tolerant.themeId)
        assertEquals(1.3f, tolerant.arrowThickness)
        assertEquals(1f, tolerant.anim.speed)
        assertTrue(tolerant.overrides.isEmpty())
    }
}
