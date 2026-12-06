package dev.chessmentor.core.vision

import dev.chessmentor.core.chess.Square

/** Resultado da leitura de uma casa. */
object Occ {
    const val EMPTY = 0
    const val WHITE = 1
    const val BLACK = -1
    /** Casa coberta (pelo overlay, por exemplo): vale qualquer coisa. */
    const val UNKNOWN = 2
    /** Há uma peça, mas a cor não é confiável (casa parcialmente encoberta). */
    const val OCCUPIED = 3
}

/** Características numéricas de uma casa, usadas para classificar. */
data class SquareFeatures(
    /** Fração de pixels internos diferentes do fundo. */
    val foreground: Float,
    /** Fração de pixels escuros (preenchimento de peça preta / contorno de branca). */
    val dark: Float,
    /** Fração de pixels claros e diferentes do fundo (preenchimento de peça branca). */
    val bright: Float,
    /** A casa é clara? Pela paridade: o canto superior esquerdo é sempre claro (a8 ou h1). */
    val lightSquare: Boolean,
    val unknown: Boolean,
    /** Fração da casa encoberta pela máscara (0–1). */
    val coveredFraction: Float = 0f,
    /** Cor de fundo estimada (0 se encoberta). Serve para achar o destaque do último lance. */
    val background: Int = 0,
) {
    fun vector() = floatArrayOf(foreground, dark, bright)
}

object SquareSampler {
    private const val FG_DIST = 70
    private const val DARK_LUM = 100
    private const val BRIGHT_LUM = 215

    /**
     * Cor de fundo da casa: mediana de faixas finas nas laterais (onde as peças
     * raramente encostam), evitando os cantos (coordenadas a–h / 1–8).
     */
    fun background(frame: RgbFrame, rect: BoardRect, col: Int, row: Int, mask: ExclusionMask): Int? {
        val sq = rect.square
        val x0 = rect.squareLeft(col)
        val y0 = rect.squareTop(row)
        val rs = ArrayList<Int>(); val gs = ArrayList<Int>(); val bs = ArrayList<Int>()
        val steps = 12
        for (strip in arrayOf(0.04f to 0.09f, 0.91f to 0.96f)) {
            for (i in 0..steps) {
                val y = (y0 + sq * (0.22f + 0.56f * i / steps)).toInt()
                for (fx in floatArrayOf(strip.first, (strip.first + strip.second) / 2, strip.second)) {
                    val x = (x0 + sq * fx).toInt()
                    if (x !in 0 until frame.width || y !in 0 until frame.height || mask.excluded(x, y)) continue
                    val c = frame[x, y]
                    rs += Colors.r(c); gs += Colors.g(c); bs += Colors.b(c)
                }
            }
        }
        if (rs.size < 6) return null
        rs.sort(); gs.sort(); bs.sort()
        return Colors.rgb(rs[rs.size / 2], gs[gs.size / 2], bs[bs.size / 2])
    }

    fun features(frame: RgbFrame, rect: BoardRect, col: Int, row: Int, mask: ExclusionMask): SquareFeatures {
        val bg = background(frame, rect, col, row, mask)
            ?: return SquareFeatures(0f, 0f, 0f, (col + row) % 2 == 0, unknown = true)
        val sq = rect.square
        val x0 = rect.squareLeft(col)
        val y0 = rect.squareTop(row)
        val n = 20
        var total = 0; var excluded = 0; var fg = 0; var dark = 0; var bright = 0
        for (iy in 0 until n) {
            val fy = 0.12f + 0.76f * iy / (n - 1)
            val y = (y0 + sq * fy).toInt()
            for (ix in 0 until n) {
                val fx = 0.15f + 0.70f * ix / (n - 1)
                // Cantos onde o app escreve as coordenadas (número em cima à esquerda,
                // letra embaixo à direita): numa casa de canto vazia elas pareceriam uma peça.
                if ((fx < 0.3f && fy < 0.3f) || (fx > 0.7f && fy > 0.7f)) continue
                val x = (x0 + sq * fx).toInt()
                if (x !in 0 until frame.width || y !in 0 until frame.height) continue
                total++
                if (mask.excluded(x, y)) { excluded++; continue }
                val c = frame[x, y]
                val l = Colors.lum(c)
                val isFg = Colors.dist(c, bg) > FG_DIST
                if (isFg) fg++
                if (l < DARK_LUM && isFg) dark++
                if (l > BRIGHT_LUM && Colors.dist(c, bg) > FG_DIST / 2) bright++
            }
        }
        val seen = total - excluded
        // Só vira "desconhecida" se quase tudo estiver encoberto: com a seta fina, o resto da casa basta.
        if (total == 0 || seen < total * 0.3f) return SquareFeatures(0f, 0f, 0f, (col + row) % 2 == 0, unknown = true, background = bg)
        return SquareFeatures(
            fg.toFloat() / seen, dark.toFloat() / seen, bright.toFloat() / seen,
            (col + row) % 2 == 0, unknown = false, coveredFraction = excluded.toFloat() / total, background = bg,
        )
    }
}

/**
 * O que a visão enxerga num quadro.
 *  - [occupancy]: por casa do TABULEIRO (a1 = 0), valores de [Occ];
 *  - [highlighted]: casas com o destaque amarelo do último lance (índices do tabuleiro);
 *  - [dimmed]: o tabuleiro está escurecido/coberto por um menu do app — não confiar no quadro.
 */
class BoardObservation(val occupancy: IntArray, val highlighted: Set<Int>, val dimmed: Boolean) {
    /** Chave para comparar observações consecutivas. */
    fun key(): String = occupancy.joinToString("") { (it + 1).toString() } + "|" + highlighted.sorted().joinToString(",")
}

/**
 * Lê as 64 casas e devolve a ocupação em índices de TABULEIRO (a1 = 0).
 *
 * Sem calibração usa regras fixas; calibrado (a partir da posição inicial, em que
 * sabemos o conteúdo de cada casa) usa o centróide mais próximo por tipo de casa,
 * o que adapta o leitor ao tema de peças/tabuleiro escolhido no app.
 */
class BoardReader {
    var whiteAtBottom: Boolean = true
        private set
    var calibrated: Boolean = false
        private set
    /** Limiares por cor de casa [clara, escura]; calibrados na posição inicial. */
    private val occThreshold = floatArrayOf(0.08f, 0.08f)
    private val colorThreshold = floatArrayOf(0.5f, 0.5f)
    /** Cores de fundo das casas claras/escuras na calibração (para detectar escurecimento). */
    private var lightBg: Int? = null
    private var darkBg: Int? = null

    /** Define a orientação sem calibrar (ex.: o jogador informou o lado). */
    fun flip(whiteAtBottom: Boolean) {
        this.whiteAtBottom = whiteAtBottom
    }

    fun boardSquare(col: Int, row: Int): Int =
        if (whiteAtBottom) Square.of(col, 7 - row) else Square.of(7 - col, row)

    fun readFeatures(frame: RgbFrame, rect: BoardRect, mask: ExclusionMask = ExclusionMask.NONE): Array<SquareFeatures> {
        return Array(64) { i -> SquareSampler.features(frame, rect, i % 8, i / 8, mask) }
    }

    /** Lê ocupação, destaque do último lance e escurecimento. */
    fun observe(frame: RgbFrame, rect: BoardRect, mask: ExclusionMask = ExclusionMask.NONE): BoardObservation {
        val feats = readFeatures(frame, rect, mask)
        val occ = IntArray(64)
        for (screen in 0 until 64) occ[boardSquare(screen % 8, screen / 8)] = classify(feats[screen])
        return BoardObservation(occ, highlights(feats), dimmed(feats))
    }

    /**
     * Casas destacadas: o fundo foge da cor típica das casas de mesma cor.
     * A cor típica é a mediana do próprio quadro (só 2 casas ficam destacadas), então
     * funciona em qualquer tema sem calibrar.
     */
    fun highlights(feats: Array<SquareFeatures>): Set<Int> {
        val out = HashSet<Int>()
        for (light in listOf(true, false)) {
            val idx = (0 until 64).filter { feats[it].lightSquare == light && feats[it].background != 0 }
            if (idx.size < 16) continue
            val ref = medianColor(idx.map { feats[it].background })
            for (i in idx) {
                if (Colors.dist(feats[i].background, ref) > HIGHLIGHT_DIST) out += boardSquare(i % 8, i / 8)
            }
        }
        // Mais que 4 casas "destacadas" não é destaque de lance (sombra, menu, animação).
        return if (out.size > 4) emptySet() else out
    }

    /** O tabuleiro está bem mais escuro (ou claro) do que na calibração? Ex.: menu com fundo escurecido. */
    private fun dimmed(feats: Array<SquareFeatures>): Boolean {
        val refLight = lightBg ?: return false
        val refDark = darkBg ?: return false
        val light = feats.filter { it.lightSquare && it.background != 0 }.map { it.background }
        val dark = feats.filter { !it.lightSquare && it.background != 0 }.map { it.background }
        if (light.size < 8 || dark.size < 8) return false
        return Colors.dist(medianColor(light), refLight) > DIM_DIST || Colors.dist(medianColor(dark), refDark) > DIM_DIST
    }

    private fun medianColor(cs: List<Int>): Int {
        fun med(f: (Int) -> Int) = cs.map(f).sorted()[cs.size / 2]
        return Colors.rgb(med(Colors::r), med(Colors::g), med(Colors::b))
    }

    /** Ocupação em índices de tabuleiro (a1 = 0) com valores de [Occ]. */
    fun read(frame: RgbFrame, rect: BoardRect, mask: ExclusionMask = ExclusionMask.NONE): IntArray {
        val feats = readFeatures(frame, rect, mask)
        val out = IntArray(64)
        for (screen in 0 until 64) out[boardSquare(screen % 8, screen / 8)] = classify(feats[screen])
        return out
    }

    fun classify(f: SquareFeatures): Int {
        if (f.unknown) return Occ.UNKNOWN
        val light = if (f.lightSquare) 0 else 1
        if (f.foreground < occThreshold[light]) return Occ.EMPTY
        if (f.coveredFraction > PARTIAL) return Occ.OCCUPIED
        return if (whiteness(f) > colorThreshold[light]) Occ.WHITE else Occ.BLACK
    }

    /**
     * Quanto da peça é "claro": brilho / (brilho + escuro). Não depende do tamanho da peça
     * nem de quanto dela está visível — ao contrário das frações brutas.
     */
    private fun whiteness(f: SquareFeatures): Float {
        val total = f.bright + f.dark
        return if (total <= 0f) 0.5f else f.bright / total
    }

    /**
     * Se o quadro mostra a posição inicial (em qualquer orientação), calibra e
     * devolve true. Primeiro testa pela ocupação "crua" (peças nas duas fileiras de cada lado).
     */
    fun calibrateFromStart(frame: RgbFrame, rect: BoardRect, mask: ExclusionMask = ExclusionMask.NONE): Boolean {
        val feats = readFeatures(frame, rect, mask)
        if (feats.any { it.unknown }) return false
        val occupied = BooleanArray(64) { feats[it].foreground >= 0.08f }
        for (row in 0 until 8) for (col in 0 until 8) {
            val shouldBe = row <= 1 || row >= 6
            if (occupied[row * 8 + col] != shouldBe) return false
        }
        // Orientação: as peças de baixo são brancas se tiverem mais pixels claros.
        fun brightness(rows: IntRange) = rows.sumOf { r -> (0 until 8).sumOf { c -> (feats[r * 8 + c].bright - feats[r * 8 + c].dark).toDouble() } }
        val bottomWhite = brightness(6..7) > brightness(0..1)
        whiteAtBottom = bottomWhite

        // Limiares por cor de casa: ocupação (vazias x peças) e cor (brancas x pretas).
        for (l in 0..1) {
            val isLight = l == 0
            val idx = (0 until 64).filter { feats[it].lightSquare == isLight }
            val empty = idx.filter { it / 8 in 2..5 }.map { feats[it].foreground }
            val pieces = idx.filter { it / 8 !in 2..5 }
            val whites = pieces.filter { (it / 8 >= 6) == bottomWhite }.map { whiteness(feats[it]) }
            val blacks = pieces.filter { (it / 8 >= 6) != bottomWhite }.map { whiteness(feats[it]) }
            val emptyMax = empty.maxOrNull() ?: 0f
            val pieceMin = pieces.minOfOrNull { feats[it].foreground } ?: 0.16f
            occThreshold[l] = ((emptyMax + pieceMin) / 2).coerceIn(0.03f, 0.12f)
            if (whites.isNotEmpty() && blacks.isNotEmpty()) {
                colorThreshold[l] = (whites.average().toFloat() + blacks.average().toFloat()) / 2
            }
        }
        lightBg = medianColor(feats.filter { it.lightSquare }.map { it.background })
        darkBg = medianColor(feats.filter { !it.lightSquare }.map { it.background })
        calibrated = true
        return true
    }

    fun resetCalibration() {
        calibrated = false
        lightBg = null
        darkBg = null
        occThreshold.fill(0.08f)
        colorThreshold.fill(0.5f)
    }

    companion object {
        private const val HIGHLIGHT_DIST = 60
        private const val DIM_DIST = 45
        /** Acima disso, a parte visível pode enganar sobre a cor da peça. */
        private const val PARTIAL = 0.25f
    }
}
