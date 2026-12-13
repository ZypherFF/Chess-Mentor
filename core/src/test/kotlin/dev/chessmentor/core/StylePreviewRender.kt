package dev.chessmentor.core

import dev.chessmentor.core.render.Demo
import dev.chessmentor.core.render.DemoScene
import dev.chessmentor.core.style.StyleSettings
import dev.chessmentor.core.style.ThemePresets
import dev.chessmentor.core.vision.BoardRect
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue

/** Generates contact sheets with every theme in every scene (build/style-previews), for visual checks. */
class StylePreviewRender {
    @Test fun renderContactSheets() {
        val out = File("build/style-previews").apply { mkdirs() }
        val board = BoardRect(30, 250, 560)
        val tileW = 310; val tileH = 340
        for ((scene, t) in listOf(DemoScene.ARROWS to 1500L, DemoScene.DANGER to 1500L, DemoScene.BRILLIANT to 330L, DemoScene.BLUNDER to 1500L, DemoScene.OPPORTUNITY to 1500L)) {
            val cols = 4
            val rows = (ThemePresets.ALL.size + cols - 1) / cols
            val sheet = BufferedImage(cols * tileW, rows * tileH, BufferedImage.TYPE_INT_RGB)
            val sg = sheet.createGraphics()
            sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            sg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            sg.color = Color(24, 24, 24); sg.fillRect(0, 0, sheet.width, sheet.height)
            for ((i, theme) in ThemePresets.ALL.withIndex()) {
                val screen = FakeScreen.render(Demo.position, width = 620, height = 900, board = board, whiteBottom = true)
                val img = BufferedImage(620, 900, BufferedImage.TYPE_INT_RGB)
                img.setRGB(0, 0, 620, 900, screen.pixels, 0, 620)
                val (overlay, _) = paintScene(StyleSettings().withTheme(theme.id), scene, t)
                img.createGraphics().apply { drawImage(overlay, 0, 0, null); dispose() }
                val crop = img.getSubimage(0, 170, 620, 680)
                val x = (i % cols) * tileW; val y = (i / cols) * tileH
                sg.drawImage(crop, x + 2, y + 2, tileW - 4, tileH - 4, null)
                sg.color = Color.WHITE; sg.font = Font(Font.SANS_SERIF, Font.BOLD, 13)
                sg.drawString(theme.name, x + 8, y + 16)
            }
            sg.dispose()
            val f = File(out, "sheet-${scene.name.lowercase()}.png")
            ImageIO.write(sheet, "png", f)
            assertTrue(f.length() > 10_000)
        }
        println("PREVIEWS em ${out.absolutePath}")
    }
}
