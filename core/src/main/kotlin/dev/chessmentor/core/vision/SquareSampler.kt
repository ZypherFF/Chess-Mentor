package dev.chessmentor.core.vision

import dev.chessmentor.core.chess.Square

/** Result of reading one square. */
object Occ {
    const val EMPTY = 0
    const val WHITE = 1
    const val BLACK = -1
    /** Covered square (e.g. by the overlay): matches anything. */
    const val UNKNOWN = 2
    /** There is a piece, but its color is unreliable (square partly covered). */
    const val OCCUPIED = 3
}

/** Numeric features used to classify a square. */
data class SquareFeatures(
    /** Fraction of inner pixels that differ from the background. */
    val foreground: Float,
    /** Fraction of dark pixels (black piece fill, white piece outline). */
    val dark: Float,
    /** Fraction of light pixels that differ from the background (white piece fill). */
    val bright: Float,
    /** Is the square light? By parity: the top-left corner is always light (a8 or h1). */
    val lightSquare: Boolean,
    val unknown: Boolean,
    /** Fraction of the square covered by the mask (0-1). */
    val coveredFraction: Float = 0f,
    /** Estimated background color (0 if covered), used to find the last-move highlight. */
    val background: Int = 0,
) {
    fun vector() = floatArrayOf(foreground, dark, bright)
}

object SquareSampler {
    private const val FG_DIST = 70
    private const val DARK_LUM = 100
    private const val BRIGHT_LUM = 215

    /**
     * Square background color: median of thin side strips, where pieces rarely reach,
     * avoiding the corners that hold coordinates.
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
                // Corners where the app draws coordinates (number top-left, letter bottom-right);
                // on an empty corner square they would look like a piece.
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
        // "Unknown" only if almost everything is covered; with a thin arrow the rest is enough.
        if (total == 0 || seen < total * 0.3f) return SquareFeatures(0f, 0f, 0f, (col + row) % 2 == 0, unknown = true, background = bg)
        return SquareFeatures(
            fg.toFloat() / seen, dark.toFloat() / seen, bright.toFloat() / seen,
            (col + row) % 2 == 0, unknown = false, coveredFraction = excluded.toFloat() / total, background = bg,
        )
    }
}

/**
 * What the vision code sees in a frame.
 *  - [occupancy]: per BOARD square (a1 = 0), [Occ] values;
 *  - [highlighted]: last-move highlight squares (board indices);
 *  - [dimmed]: the board is darkened or covered by an app menu, so distrust the frame.
 */
class BoardObservation(val occupancy: IntArray, val highlighted: Set<Int>, val dimmed: Boolean) {
    /** Key for comparing consecutive observations. */
    fun key(): String = occupancy.joinToString("") { (it + 1).toString() } + "|" + highlighted.sorted().joinToString(",")
}

/**
 * Reads the 64 squares and returns occupancy in BOARD indices (a1 = 0).
 *
 * Uncalibrated it uses fixed rules. Calibrated from the starting position it uses the nearest
 * centroid per square type, adapting to the chosen piece and board theme.
 */
class BoardReader {
    var whiteAtBottom: Boolean = true
        private set
    var calibrated: Boolean = false
        private set
    /** Thresholds per square color [light, dark], calibrated at the starting position. */
    private val occThreshold = floatArrayOf(0.08f, 0.08f)
    private val colorThreshold = floatArrayOf(0.5f, 0.5f)
    /** Light and dark background colors at calibration (to detect dimming). */
    private var lightBg: Int? = null
    private var darkBg: Int? = null

    /** Sets the orientation without calibrating (e.g. the player told which side). */
    fun flip(whiteAtBottom: Boolean) {
        this.whiteAtBottom = whiteAtBottom
    }

    fun boardSquare(col: Int, row: Int): Int =
        if (whiteAtBottom) Square.of(col, 7 - row) else Square.of(7 - col, row)

    fun readFeatures(frame: RgbFrame, rect: BoardRect, mask: ExclusionMask = ExclusionMask.NONE): Array<SquareFeatures> {
        return Array(64) { i -> SquareSampler.features(frame, rect, i % 8, i / 8, mask) }
    }

    /** Reads occupancy, last-move highlight and dimming. */
    fun observe(frame: RgbFrame, rect: BoardRect, mask: ExclusionMask = ExclusionMask.NONE): BoardObservation {
        val feats = readFeatures(frame, rect, mask)
        val occ = IntArray(64)
        for (screen in 0 until 64) occ[boardSquare(screen % 8, screen / 8)] = classify(feats[screen])
        return BoardObservation(occ, highlights(feats), dimmed(feats))
    }

    /**
     * Highlighted squares: the background departs from the typical color of same-colored squares.
     * The typical color is the frame's own median, so it works on any theme without calibration.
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
        // More than 4 highlighted squares is not a move highlight (shadow, menu, animation).
        return if (out.size > 4) emptySet() else out
    }

    /** Is the board much darker or lighter than at calibration (e.g. a dimming menu)? */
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

    /** Occupancy in board indices (a1 = 0) with [Occ] values. */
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
     * How light the piece is: light / (light + dark). Independent of piece size and of how
     * much of it is visible.
     */
    private fun whiteness(f: SquareFeatures): Float {
        val total = f.bright + f.dark
        return if (total <= 0f) 0.5f else f.bright / total
    }

    /**
     * If the frame shows the starting position (either orientation), calibrates and returns true.
     * First checks raw occupancy (pieces on the two ranks of each side).
     */
    fun calibrateFromStart(frame: RgbFrame, rect: BoardRect, mask: ExclusionMask = ExclusionMask.NONE): Boolean {
        val feats = readFeatures(frame, rect, mask)
        if (feats.any { it.unknown }) return false
        val occupied = BooleanArray(64) { feats[it].foreground >= 0.08f }
        for (row in 0 until 8) for (col in 0 until 8) {
            val shouldBe = row <= 1 || row >= 6
            if (occupied[row * 8 + col] != shouldBe) return false
        }
        // Orientation: the bottom pieces are white if they have more light pixels.
        fun brightness(rows: IntRange) = rows.sumOf { r -> (0 until 8).sumOf { c -> (feats[r * 8 + c].bright - feats[r * 8 + c].dark).toDouble() } }
        val bottomWhite = brightness(6..7) > brightness(0..1)
        whiteAtBottom = bottomWhite

        // Per square color thresholds: occupancy (empty vs. piece) and color (white vs. black).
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
        /** Above this, the visible part may mislead about the piece color. */
        private const val PARTIAL = 0.25f
    }
}
