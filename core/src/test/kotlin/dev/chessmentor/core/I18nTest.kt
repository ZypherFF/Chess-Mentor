package dev.chessmentor.core

import dev.chessmentor.core.hints.HintLevel
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.i18n.Lang
import dev.chessmentor.core.render.DemoScene
import dev.chessmentor.core.review.MoveClass
import dev.chessmentor.core.review.OpeningBook
import dev.chessmentor.core.session.EngineSource
import dev.chessmentor.core.session.PlayerSide
import dev.chessmentor.core.style.ArrowEntrance
import dev.chessmentor.core.style.ArrowStyle
import dev.chessmentor.core.style.BadgePalette
import dev.chessmentor.core.style.ColorSlot
import dev.chessmentor.core.style.ThemePresets
import dev.chessmentor.core.chess.Move
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class I18nTest {
    @AfterEach fun reset() { L.lang = Lang.DEFAULT }

    private fun allLabels(): List<String> =
        HintLevel.entries.map { it.label } + MoveClass.entries.map { it.label } + EngineSource.entries.map { it.label } +
            PlayerSide.entries.map { it.label } + ArrowEntrance.entries.map { it.label } + ArrowStyle.entries.map { it.label } +
            BadgePalette.entries.map { it.label } + DemoScene.entries.map { it.label } +
            ColorSlot.entries.flatMap { listOf(it.group, it.label) } + ThemePresets.ALL.map { it.name }

    @Test fun `english is the default`() {
        assertEquals(Lang.EN, Lang.DEFAULT)
        assertEquals(Lang.EN, L.lang)
        assertEquals("Blunder", MoveClass.BLUNDER.label)
    }

    @Test fun `language codes`() {
        assertEquals(Lang.PT_BR, Lang.fromCode("pt-BR"))
        assertEquals(Lang.PT_BR, Lang.fromCode("pt_br"))
        assertEquals(Lang.PT_BR, Lang.fromCode("pt"))
        assertEquals(Lang.ES, Lang.fromCode("es-MX"))
        assertEquals(Lang.EN, Lang.fromCode("fr"))
        assertEquals(Lang.EN, Lang.fromCode(null))
    }

    @Test fun `every text exists in all three languages`() {
        for (lang in Lang.entries) {
            L.lang = lang
            assertTrue(allLabels().none { it.isBlank() }, "vazio em $lang")
        }
    }

    @Test fun `changing the language changes the texts`() {
        L.lang = Lang.EN; val en = MoveClass.BLUNDER.label to HintLevel.FULL.label
        L.lang = Lang.PT_BR; val pt = MoveClass.BLUNDER.label to HintLevel.FULL.label
        L.lang = Lang.ES; val es = MoveClass.BLUNDER.label to HintLevel.FULL.label
        assertEquals("Capivarada", pt.first)
        assertNotEquals(en, pt); assertNotEquals(en, es); assertNotEquals(pt, es)
    }

    @Test fun `opening names are translated`() {
        val moves = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5").map { Move.parseUci(it) }
        L.lang = Lang.EN; assertEquals("Ruy Lopez", OpeningBook.DEFAULT.name(moves))
        L.lang = Lang.ES; assertEquals("Ruy López", OpeningBook.DEFAULT.name(moves))
        val london = listOf("d2d4", "d7d5", "c1f4", "g8f6", "e2e3").map { Move.parseUci(it) }
        L.lang = Lang.PT_BR; assertEquals("Londres", OpeningBook.DEFAULT.name(london))
        L.lang = Lang.EN; assertEquals("London System", OpeningBook.DEFAULT.name(london))
    }
}
