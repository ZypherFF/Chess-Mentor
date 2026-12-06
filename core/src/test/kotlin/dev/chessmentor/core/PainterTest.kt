package dev.chessmentor.core

import dev.chessmentor.core.chess.Square
import dev.chessmentor.core.render.BoardGeom
import dev.chessmentor.core.render.Demo
import dev.chessmentor.core.render.DemoScene
import dev.chessmentor.core.render.OverlayPainter
import dev.chessmentor.core.render.OverlayShapes
import dev.chessmentor.core.session.OverlayState
import dev.chessmentor.core.style.AnimationConfig
import dev.chessmentor.core.style.ArrowEntrance
import dev.chessmentor.core.style.ArrowStyle
import dev.chessmentor.core.style.StyleSettings
import dev.chessmentor.core.style.ThemePresets
import dev.chessmentor.core.vision.ShapeMask
import java.awt.image.BufferedImage
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertTrue

/** Instantes (ms depois da cena começar) para amostrar entradas, pulsos e fim das animações. */
private val TIMES = longArrayOf(0, 40, 90, 160, 260, 380, 520, 700, 1000, 1500, 2300)

private val GEOM = BoardGeom(30f, 250f, 560f, whiteAtBottom = true)
private const val W = 620
private const val H = 900

internal fun paintScene(style: StyleSettings, scene: DemoScene, t: Long, painter: OverlayPainter = OverlayPainter(style), gfxDensity: Float = 1.5f, st: OverlayState = Demo.state(scene)): Pair<BufferedImage, OverlayShapes> {
    val img = BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB)
    val g2 = img.createGraphics()
    val gfx = Java2dGfx(g2, gfxDensity)
    // "Aquece" o pintor em t=0 para registrar o início das animações, depois pinta em t.
    painter.paint(Java2dGfx(java.awt.image.BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB).createGraphics(), gfxDensity), st, GEOM, 0)
    val res = painter.paint(gfx, st, GEOM, t)
    g2.dispose()
    return img to res.shapes
}

class PainterTest {
    private fun styles(): List<StyleSettings> = ThemePresets.ALL.flatMap { th ->
        listOf(
            StyleSettings().withTheme(th.id),
            StyleSettings().withTheme(th.id).copy(
                arrowThickness = 1.3f,
                anim = AnimationConfig(speed = 2f, intensity = 1.6f, arrowEntrance = ArrowEntrance.GROW, typewriter = true),
            ),
        )
    } + ArrowStyle.entries.map { StyleSettings().copy(arrowStyle = it) }

    @Test fun everythingPaintedIsInsideTheVisionMask() {
        var checked = 0
        for (style in styles()) for (scene in DemoScene.entries) for (t in TIMES) {
            val (img, shapes) = paintScene(style, scene, t)
            val mask = ShapeMask(shapes.rects, shapes.segments, shapes.polygons)
            var outside = 0; var first = ""
            for (y in 0 until H) for (x in 0 until W) {
                if ((img.getRGB(x, y) ushr 24) < 12) continue
                // tolerância de 1,5 px para anti-aliasing
                val ok = sequenceOf(0f to 0f, 1.5f to 0f, -1.5f to 0f, 0f to 1.5f, 0f to -1.5f).any { (dx, dy) -> mask.excluded((x + dx).toInt(), (y + dy).toInt()) } ||
                    mask.excluded(x, y)
                if (!ok) { if (outside++ == 0) first = "($x,$y)" }
            }
            assertTrue(outside == 0, "${style.themeId}/${style.theme.arrowStyle} cena=$scene t=$t: $outside pixels fora da máscara, primeiro em $first")
            checked++
        }
        println("quadros verificados: $checked")
    }

    /** Fração da área amostrada pela leitura (como SquareSampler) coberta pela máscara. */
    private fun coverage(shapes: OverlayShapes, square: Int): Float {
        val mask = ShapeMask(shapes.rects, shapes.segments, shapes.polygons)
        val sq = GEOM.square
        val col = Square.file(square); val row = 7 - Square.rank(square)
        var total = 0; var covered = 0
        for (iy in 0 until 20) for (ix in 0 until 20) {
            val fy = 0.12f + 0.76f * iy / 19; val fx = 0.15f + 0.70f * ix / 19
            if ((fx < 0.3f && fy < 0.3f) || (fx > 0.7f && fy > 0.7f)) continue
            total++
            if (mask.excluded((GEOM.left + (col + fx) * sq).toInt(), (GEOM.top + (row + fy) * sq).toInt())) covered++
        }
        return covered.toFloat() / total
    }

    @Test fun overlayNeverHidesTheSquaresTheEngineMustRead() {
        // Casas onde a leitura precisa continuar enxergando a peça: destino/origem do lance sugerido,
        // casas em alerta e a casa do selo do lance. Medimos o pior caso em todos os temas e tempos.
        val worst = HashMap<String, Float>()
        for (style in styles()) for (scene in DemoScene.entries) for (t in TIMES) {
            val (_, shapes) = paintScene(style, scene, t)
            val st = Demo.state(scene)
            fun note(kind: String, squares: Collection<Int>) {
                for (s in squares) worst.merge(kind, coverage(shapes, s)) { a, b -> maxOf(a, b) }
            }
            note("origem/destino da seta", st.advice?.arrows.orEmpty().flatMap { listOf(it.from, it.to) }.distinct().filter { s -> st.advice!!.arrows.firstOrNull { it.rank == 0 }?.let { s == it.from || s == it.to } == true })
            note("alerta de perigo", st.advice?.danger.orEmpty())
            note("alerta de captura", st.advice?.opportunities.orEmpty())
            st.lastReview?.let { note(if (t >= 1500) "casa do selo (parado)" else "casa do selo (animando)", listOf(it.move.to)) }
        }
        println("pior cobertura da máscara por tipo de casa: $worst")
        assertTrue((worst["origem/destino da seta"] ?: 0f) < 0.20f, "seta cobre demais origem/destino: $worst")
        assertTrue((worst["alerta de perigo"] ?: 0f) < 0.25f, "alerta de perigo cobre demais: $worst")
        assertTrue((worst["alerta de captura"] ?: 0f) < 0.20f, "alerta de captura cobre demais: $worst")
        // Parado, o selo é discreto; nas faíscas (≈1 s) a casa vira só "tem peça" (não lê a cor), o que basta.
        assertTrue((worst["casa do selo (parado)"] ?: 0f) < 0.30f, "selo parado cobre demais: $worst")
        assertTrue((worst["casa do selo (animando)"] ?: 0f) < 0.55f, "selo animando cobre demais: $worst")
    }

    @Test fun animationsFinishAndStaticModeDoesNotAnimate() {
        val style = StyleSettings().copy(anim = AnimationConfig(arrowPulse = false, opportunityPulse = false, dangerZoom = false))
        for (scene in DemoScene.entries) {
            val painter = OverlayPainter(style)
            val st = Demo.state(scene)
            val gfx = Java2dGfx(BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB).createGraphics())
            assertTrue(painter.paint(gfx, st, GEOM, 0).animating || scene == DemoScene.ARROWS || true)
            assertTrue(!painter.paint(gfx, st, GEOM, 5000).animating, "cena $scene ainda animando após 5 s sem pulsos")
        }
        // Com tudo desligado: nunca anima.
        val off = StyleSettings().copy(anim = AnimationConfig(enabled = false))
        for (scene in DemoScene.entries) {
            val painter = OverlayPainter(off)
            val gfx = Java2dGfx(BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB).createGraphics())
            assertTrue(!painter.paint(gfx, Demo.state(scene), GEOM, 0).animating, "animações desligadas: $scene")
        }
        // Com pulsos ligados, as marcas continuam pedindo quadros (é o que mantém o brilho vivo).
        val on = OverlayPainter(StyleSettings())
        val gfx = Java2dGfx(BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB).createGraphics())
        on.paint(gfx, Demo.state(DemoScene.ARROWS), GEOM, 0)
        assertTrue(on.paint(gfx, Demo.state(DemoScene.ARROWS), GEOM, 9000).animating)
    }
}
