package dev.chessmentor.core.vision

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Encontra o tabuleiro 8x8 num quadro de tela sem depender do tema de cores.
 *
 * Ideia: em linhas que cortam a faixa livre de peças (topo/base de cada casa, ou
 * fileiras vazias), a linha de pixels vira 8 "faixas" de mesma largura alternando
 * claro/escuro. Coletamos essas linhas, agrupamos por (x inicial, largura) e
 * deduzimos o quadrado do tabuleiro.
 */
class BoardLocator(
    /** Diferença máxima por canal para dois pixels pertencerem à mesma faixa. */
    private val colorTolerance: Int = 24,
    /** Menor tabuleiro aceito, como fração do menor lado da tela. */
    private val minBoardFraction: Float = 0.4f,
) {
    private data class Run(val start: Int, var length: Int, val color: Int)
    private data class Hit(val y: Int, val x0: Int, val square: Float)

    fun locate(frame: RgbFrame, rowStep: Int = 2, mask: ExclusionMask = ExclusionMask.NONE): BoardRect? {
        val minSquare = min(frame.width, frame.height) * minBoardFraction / 8f
        val hits = ArrayList<Hit>()
        var y = 0
        while (y < frame.height) {
            findCheckerRow(frame, y, minSquare)?.let { hits += it }
            y += rowStep
        }
        if (hits.size < 4) return null

        // Agrupa por x0 e largura parecidos; escolhe o maior grupo.
        val groups = mutableListOf<MutableList<Hit>>()
        for (h in hits.sortedBy { it.square }) {
            val g = groups.firstOrNull { grp ->
                val ref = grp[grp.size / 2]
                abs(ref.x0 - h.x0) <= max(3f, ref.square * 0.08f) && abs(ref.square - h.square) <= max(2f, ref.square * 0.05f)
            }
            if (g != null) g += h else groups += mutableListOf(h)
        }
        val best = groups.maxByOrNull { it.size } ?: return null
        val square = best.map { it.square }.sorted()[best.size / 2]
        val size = (square * 8).roundToInt()
        val left = best.map { it.x0 }.sorted()[best.size / 2]
        val minY = best.minOf { it.y }
        val maxY = best.maxOf { it.y }
        // Exigir cobertura vertical: as linhas boas devem se espalhar por boa parte do tabuleiro.
        if (maxY - minY < size * 0.5f) return null
        val top = if (abs((maxY - minY) - size) <= square * 0.35f) {
            ((minY + maxY + rowStep) / 2f - size / 2f).roundToInt()
        } else minY
        val rect = BoardRect(left, max(0, top), size)
        if (rect.right > frame.width || rect.bottom > frame.height) return null
        return if (verify(frame, rect, mask)) rect else null
    }

    /** Uma linha contém 8 faixas consecutivas de largura igual alternando claro/escuro? */
    private fun findCheckerRow(frame: RgbFrame, y: Int, minSquare: Float): Hit? {
        val runs = runs(frame, y)
        if (runs.size < 8) return null
        for (i in 0..runs.size - 8) {
            val w = runs[i].length
            if (w < minSquare) continue
            val tol = max(3f, w * 0.07f)
            var ok = true
            var total = 0
            var lastDiff = 0
            for (k in 0 until 8) {
                val r = runs[i + k]
                if (abs(r.length - w) > tol) { ok = false; break }
                total += r.length
                if (k > 0) {
                    // Alternância clara/escura: a diferença de luminância troca de sinal a cada casa.
                    val diff = Colors.lum(r.color) - Colors.lum(runs[i + k - 1].color)
                    if (diff == 0 || (lastDiff != 0 && (diff > 0) == (lastDiff > 0))) { ok = false; break }
                    lastDiff = diff
                }
            }
            if (!ok) continue
            // Casas de mesma paridade devem ter cores parecidas (permitindo até 2 destacadas).
            var mismatches = 0
            for (k in 2 until 8) {
                if (Colors.maxChannelDist(runs[i + k].color, runs[i + k - 2].color) > colorTolerance * 2) mismatches++
            }
            if (mismatches > 3) continue
            return Hit(y, runs[i].start, total / 8f)
        }
        return null
    }

    private fun runs(frame: RgbFrame, y: Int): List<Run> {
        val out = ArrayList<Run>()
        val base = y * frame.width
        var start = 0
        var ref = frame.pixels[base]
        for (x in 1 until frame.width) {
            val c = frame.pixels[base + x]
            if (Colors.maxChannelDist(c, ref) > colorTolerance) {
                out += Run(start, x - start, frame.pixels[base + (start + x) / 2])
                start = x
                ref = c
            }
        }
        out += Run(start, frame.width - start, frame.pixels[base + (start + frame.width) / 2])
        // Funde faixas minúsculas (anti-aliasing, coordenadas desenhadas) na anterior.
        val merged = ArrayList<Run>()
        for (r in out) {
            if (r.length <= 3 && merged.isNotEmpty()) merged.last().length += r.length
            else if (merged.isNotEmpty() && Colors.maxChannelDist(merged.last().color, r.color) <= colorTolerance) {
                merged.last().length += r.length
            } else merged += r.copy()
        }
        return merged
    }

    /**
     * Confere o padrão xadrez amostrando o fundo de cada casa. Casas cujo fundo está
     * encoberto (máscara do overlay) são ignoradas. Barato: dá para rodar a cada quadro.
     */
    fun verify(frame: RgbFrame, rect: BoardRect, mask: ExclusionMask = ExclusionMask.NONE): Boolean =
        check(frame, rect, mask) == BoardCheck.VISIBLE

    /**
     * Como [verify], mas distingue "tabuleiro sumiu" de "tabuleiro encoberto pelo nosso
     * próprio overlay" (ex.: gaveta aberta) — no segundo caso não devemos procurar de novo.
     */
    fun check(frame: RgbFrame, rect: BoardRect, mask: ExclusionMask = ExclusionMask.NONE): BoardCheck {
        if (rect.left < 0 || rect.top < 0 || rect.right > frame.width || rect.bottom > frame.height) return BoardCheck.GONE
        val lums = arrayOfNulls<Int>(64)
        for (row in 0 until 8) for (col in 0 until 8) {
            lums[row * 8 + col] = SquareSampler.background(frame, rect, col, row, mask)?.let { Colors.lum(it) }
        }
        val seen = (0 until 64).filter { lums[it] != null }
        if (seen.size < 40) return BoardCheck.OCCLUDED
        // Paridade (col+row) par = casa clara (o canto superior esquerdo é sempre claro).
        val even = seen.filter { ((it % 8) + (it / 8)) % 2 == 0 }.map { lums[it]!! }.sorted()
        val odd = seen.filter { ((it % 8) + (it / 8)) % 2 == 1 }.map { lums[it]!! }.sorted()
        if (even.isEmpty() || odd.isEmpty()) return BoardCheck.GONE
        val evenMed = even[even.size / 2]
        val oddMed = odd[odd.size / 2]
        if (evenMed - oddMed < 15) return BoardCheck.GONE
        val threshold = (evenMed + oddMed) / 2
        var wrong = 0
        for (i in seen) {
            val light = lums[i]!! > threshold
            val shouldBeLight = ((i % 8) + (i / 8)) % 2 == 0
            if (light != shouldBeLight) wrong++
        }
        return if (wrong <= 6) BoardCheck.VISIBLE else BoardCheck.GONE
    }
}

enum class BoardCheck { VISIBLE, OCCLUDED, GONE }
