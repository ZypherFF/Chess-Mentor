package dev.chessmentor.core.engine

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Side

/** Avaliação. Sempre do ponto de vista das BRANCAS depois de normalizada. */
sealed class Score {
    data class Cp(val value: Int) : Score()
    /** Mate em [moves] lances (positivo = brancas dão mate). */
    data class Mate(val moves: Int) : Score()

    /** Centipeões equivalentes, saturando mates em ±10000. */
    fun toCp(): Int = when (this) {
        is Cp -> value
        is Mate -> if (moves > 0) 10000 - moves else -10000 - moves
    }

    fun negate(): Score = when (this) {
        is Cp -> Cp(-value)
        is Mate -> Mate(-moves)
    }

    fun forSide(side: Side): Score = if (side == Side.WHITE) this else negate()

    fun display(): String = when (this) {
        is Cp -> String.format(java.util.Locale.US, "%+.1f", value / 100.0)
        is Mate -> if (moves > 0) "M$moves" else "-M${-moves}"
    }
}

data class PvLine(
    val multipv: Int,
    val depth: Int,
    /** Do ponto de vista das brancas. */
    val score: Score,
    val moves: List<Move>,
) {
    val bestMove: Move? get() = moves.firstOrNull()
}

data class Analysis(
    val fen: String,
    val depth: Int,
    /** Ordenadas por multipv (1 = melhor). */
    val lines: List<PvLine>,
    val bestMove: Move?,
    val complete: Boolean,
) {
    val best: PvLine? get() = lines.firstOrNull()
}

sealed class SearchLimit {
    data class Depth(val depth: Int) : SearchLimit()
    data class MoveTime(val millis: Long) : SearchLimit()
    data class Nodes(val nodes: Long) : SearchLimit()

    fun goCommand(): String = when (this) {
        is Depth -> "go depth $depth"
        is MoveTime -> "go movetime $millis"
        is Nodes -> "go nodes $nodes"
    }
}

/** Interpretação das linhas "info ..." do protocolo UCI. */
object UciParser {
    data class Info(
        val depth: Int,
        val multipv: Int,
        /** Do ponto de vista de quem joga. */
        val score: Score?,
        val pv: List<Move>,
        val isBound: Boolean,
    )

    fun parseInfo(line: String): Info? {
        if (!line.startsWith("info ")) return null
        val t = line.split(' ').filter { it.isNotEmpty() }
        var depth = -1
        var multipv = 1
        var score: Score? = null
        var bound = false
        val pv = mutableListOf<Move>()
        var i = 1
        while (i < t.size) {
            when (t[i]) {
                "depth" -> { depth = t.getOrNull(i + 1)?.toIntOrNull() ?: -1; i += 2 }
                "multipv" -> { multipv = t.getOrNull(i + 1)?.toIntOrNull() ?: 1; i += 2 }
                "score" -> {
                    val kind = t.getOrNull(i + 1)
                    val v = t.getOrNull(i + 2)?.toIntOrNull()
                    if (v != null) score = if (kind == "mate") Score.Mate(v) else Score.Cp(v)
                    i += 3
                    if (t.getOrNull(i) == "lowerbound" || t.getOrNull(i) == "upperbound") { bound = true; i++ }
                }
                "pv" -> {
                    for (j in i + 1 until t.size) {
                        val m = runCatching { Move.parseUci(t[j]) }.getOrNull() ?: break
                        pv += m
                    }
                    i = t.size
                }
                "string" -> i = t.size
                else -> i++
            }
        }
        if (depth < 0 || score == null || pv.isEmpty()) return null
        return Info(depth, multipv, score, pv, bound)
    }

    fun parseBestMove(line: String): Move? {
        if (!line.startsWith("bestmove")) return null
        val tok = line.split(' ').getOrNull(1) ?: return null
        if (tok == "(none)" || tok == "0000") return null
        return runCatching { Move.parseUci(tok) }.getOrNull()
    }
}
