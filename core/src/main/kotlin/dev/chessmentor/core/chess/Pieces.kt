package dev.chessmentor.core.chess

/**
 * Peças são codificadas como Int: positivo = brancas, negativo = pretas, 0 = vazio.
 * Valor absoluto: 1 peão, 2 cavalo, 3 bispo, 4 torre, 5 dama, 6 rei.
 */
object Piece {
    const val EMPTY = 0
    const val PAWN = 1
    const val KNIGHT = 2
    const val BISHOP = 3
    const val ROOK = 4
    const val QUEEN = 5
    const val KING = 6

    fun type(piece: Int): Int = if (piece < 0) -piece else piece
    fun sideOf(piece: Int): Side? = when {
        piece > 0 -> Side.WHITE
        piece < 0 -> Side.BLACK
        else -> null
    }
    fun of(type: Int, side: Side): Int = type * side.sign

    /** Valor material aproximado em centipeões. */
    fun value(type: Int): Int = when (type) {
        PAWN -> 100
        KNIGHT -> 300
        BISHOP -> 320
        ROOK -> 500
        QUEEN -> 900
        KING -> 20000
        else -> 0
    }

    fun fenChar(piece: Int): Char {
        val c = when (type(piece)) {
            PAWN -> 'p'; KNIGHT -> 'n'; BISHOP -> 'b'; ROOK -> 'r'; QUEEN -> 'q'; KING -> 'k'
            else -> error("peça inválida: $piece")
        }
        return if (piece > 0) c.uppercaseChar() else c
    }

    fun fromFenChar(c: Char): Int {
        val type = when (c.lowercaseChar()) {
            'p' -> PAWN; 'n' -> KNIGHT; 'b' -> BISHOP; 'r' -> ROOK; 'q' -> QUEEN; 'k' -> KING
            else -> throw IllegalArgumentException("caractere de peça inválido: $c")
        }
        return if (c.isUpperCase()) type else -type
    }

    /** Letra usada na notação SAN (inglês, padrão PGN). */
    fun sanLetter(type: Int): String = when (type) {
        KNIGHT -> "N"; BISHOP -> "B"; ROOK -> "R"; QUEEN -> "Q"; KING -> "K"; else -> ""
    }
}

enum class Side(val sign: Int) {
    WHITE(1), BLACK(-1);

    val opposite: Side get() = if (this == WHITE) BLACK else WHITE
}

/** Casas: índice = rank * 8 + file, com a1 = 0, h1 = 7, a8 = 56, h8 = 63. */
object Square {
    fun of(file: Int, rank: Int): Int = rank * 8 + file
    fun file(sq: Int): Int = sq and 7
    fun rank(sq: Int): Int = sq shr 3
    fun onBoard(file: Int, rank: Int): Boolean = file in 0..7 && rank in 0..7
    fun name(sq: Int): String = "${'a' + file(sq)}${'1' + rank(sq)}"
    fun parse(name: String): Int {
        require(name.length == 2) { "casa inválida: $name" }
        val f = name[0] - 'a'
        val r = name[1] - '1'
        require(onBoard(f, r)) { "casa inválida: $name" }
        return of(f, r)
    }
}

/** Lance no formato UCI. [promotion] é o tipo da peça promovida (0 se não houver). */
data class Move(val from: Int, val to: Int, val promotion: Int = 0) {
    fun uci(): String = buildString {
        append(Square.name(from)); append(Square.name(to))
        if (promotion != 0) append(Piece.fenChar(-promotion))
    }

    override fun toString(): String = uci()

    companion object {
        fun parseUci(text: String): Move {
            require(text.length == 4 || text.length == 5) { "lance UCI inválido: $text" }
            val promo = if (text.length == 5) Piece.type(Piece.fromFenChar(text[4])) else 0
            return Move(Square.parse(text.substring(0, 2)), Square.parse(text.substring(2, 4)), promo)
        }
    }
}
