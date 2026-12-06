package dev.chessmentor.core.chess

object San {
    /** Converte um lance legal para SAN (ex.: "Nf3", "exd5", "O-O", "e8=Q+"). */
    fun of(pos: Position, move: Move): String {
        val piece = pos[move.from]
        val type = Piece.type(piece)
        val after = pos.play(move)
        val suffix = when {
            after.isCheckmate() -> "#"
            after.inCheck() -> "+"
            else -> ""
        }
        if (type == Piece.KING && kotlin.math.abs(move.to - move.from) == 2) {
            return (if (move.to > move.from) "O-O" else "O-O-O") + suffix
        }
        val capture = pos.capturedBy(move) != 0
        val sb = StringBuilder()
        if (type == Piece.PAWN) {
            if (capture) sb.append('a' + Square.file(move.from)).append('x')
            sb.append(Square.name(move.to))
            if (move.promotion != 0) sb.append('=').append(Piece.sanLetter(move.promotion))
        } else {
            sb.append(Piece.sanLetter(type))
            val rivals = pos.legalMoves().filter {
                it.to == move.to && it.from != move.from && pos[it.from] == piece
            }
            if (rivals.isNotEmpty()) {
                val sameFile = rivals.any { Square.file(it.from) == Square.file(move.from) }
                val sameRank = rivals.any { Square.rank(it.from) == Square.rank(move.from) }
                when {
                    !sameFile -> sb.append('a' + Square.file(move.from))
                    !sameRank -> sb.append('1' + Square.rank(move.from))
                    else -> sb.append(Square.name(move.from))
                }
            }
            if (capture) sb.append('x')
            sb.append(Square.name(move.to))
        }
        return sb.append(suffix).toString()
    }

    /** Interpreta SAN na posição dada. Lança exceção se não houver lance correspondente. */
    fun parse(pos: Position, san: String): Move {
        val clean = san.trim().trimEnd('+', '#', '!', '?')
        return pos.legalMoves().firstOrNull { of(pos, it).trimEnd('+', '#') == clean }
            ?: throw IllegalArgumentException("lance SAN inválido nesta posição: $san")
    }
}

/** Partida rastreada: posição inicial + lances. */
class Game(val initial: Position = Position.start()) {
    private val _moves = mutableListOf<Move>()
    private val _positions = mutableListOf(initial)

    val moves: List<Move> get() = _moves
    val positions: List<Position> get() = _positions
    val current: Position get() = _positions.last()

    fun play(move: Move): Position {
        require(current.isLegal(move)) { "lance ilegal: $move em ${current.toFen()}" }
        val next = current.play(move)
        _moves += move
        _positions += next
        return next
    }

    fun sanMoves(): List<String> = _moves.mapIndexed { i, m -> San.of(_positions[i], m) }

    fun toPgn(headers: Map<String, String> = emptyMap(), result: String = "*"): String = buildString {
        val all = linkedMapOf(
            "Event" to dev.chessmentor.core.i18n.L.t("Game vs bot", "Partida contra bot", "Partida contra bot"),
            "Site" to "Chess.com (app)",
            "White" to "?",
            "Black" to "?",
            "Result" to result,
        )
        all.putAll(headers)
        if (initial.toFen() != Position.START_FEN) {
            all["SetUp"] = "1"; all["FEN"] = initial.toFen()
        }
        for ((k, v) in all) append("[$k \"$v\"]\n")
        append('\n')
        val sans = sanMoves()
        var moveNo = initial.fullmoveNumber
        var white = initial.sideToMove == Side.WHITE
        val body = StringBuilder()
        for ((i, s) in sans.withIndex()) {
            if (white) body.append("$moveNo. ")
            else if (i == 0) body.append("$moveNo... ")
            body.append(s).append(' ')
            if (!white) moveNo++
            white = !white
        }
        body.append(result)
        append(body.toString().trim())
        append('\n')
    }
}
