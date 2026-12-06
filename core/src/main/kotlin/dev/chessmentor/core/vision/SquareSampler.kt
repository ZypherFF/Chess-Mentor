package dev.chessmentor.core.vision

import dev.chessmentor.core.chess.Square

/** Resultado da leitura de uma casa. */
object Occ {
    const val EMPTY = 0
    const val WHITE = 1
    const val BLACK = -1
    /** Casa coberta (pelo overlay, por exemplo): vale qualquer coisa. */
    const val UNKNOWN = 2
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
            ?: return SquareFeatures(0f, 0f, 0f, false, unknown = true)
        val sq = rect.square
        val x0 = rect.squareLeft(col)
        val y0 = rect.squareTop(row)
        val n = 20
        var total = 0; var excluded = 0; var fg = 0; var dark = 0; var bright = 0
        for (iy in 0 until n) {
            val y = (y0 + sq * (0.12f + 0.76f * iy / (n - 1))).toInt()
            for (ix in 0 until n) {
                val x = (x0 + sq * (0.15f + 0.70f * ix / (n - 1))).toInt()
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
        if (total == 0 || seen < total * 0.4f) return SquareFeatures(0f, 0f, 0f, false, unknown = true)
        return SquareFeatures(
            fg.toFloat() / seen, dark.toFloat() / seen, bright.toFloat() / seen,
            (col + row) % 2 == 0, unknown = false,
        )
    }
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
    /** [claro/escuro][vazio, branca, preta] -> centróide */
    private val centroids = Array(2) { arrayOfNulls<FloatArray>(3) }

    fun boardSquare(col: Int, row: Int): Int =
        if (whiteAtBottom) Square.of(col, 7 - row) else Square.of(7 - col, row)

    fun readFeatures(frame: RgbFrame, rect: BoardRect, mask: ExclusionMask = ExclusionMask.NONE): Array<SquareFeatures> {
        return Array(64) { i -> SquareSampler.features(frame, rect, i % 8, i / 8, mask) }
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
        if (calibrated) {
            val set = centroids[if (f.lightSquare) 0 else 1]
            var best = 0; var bestD = Float.MAX_VALUE
            for (k in 0 until 3) {
                val c = set[k] ?: continue
                val v = f.vector()
                var d = 0f
                for (j in v.indices) { val e = v[j] - c[j]; d += e * e }
                if (d < bestD) { bestD = d; best = k }
            }
            return intArrayOf(Occ.EMPTY, Occ.WHITE, Occ.BLACK)[best]
        }
        if (f.foreground < 0.08f) return Occ.EMPTY
        return if (f.bright > f.dark) Occ.WHITE else Occ.BLACK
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

        val sums = Array(2) { Array(3) { FloatArray(3) } }
        val counts = Array(2) { IntArray(3) }
        for (i in 0 until 64) {
            val row = i / 8
            val k = when {
                row in 2..5 -> 0
                (row >= 6) == bottomWhite -> 1
                else -> 2
            }
            val l = if (feats[i].lightSquare) 0 else 1
            val v = feats[i].vector()
            for (j in v.indices) sums[l][k][j] += v[j]
            counts[l][k]++
        }
        for (l in 0..1) for (k in 0..2) {
            centroids[l][k] = if (counts[l][k] == 0) null else FloatArray(3) { sums[l][k][it] / counts[l][k] }
        }
        calibrated = true
        return true
    }

    fun resetCalibration() {
        calibrated = false
        for (l in 0..1) for (k in 0..2) centroids[l][k] = null
    }
}
