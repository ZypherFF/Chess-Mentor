package dev.chessmentor.core.chess

/**
 * Posição imutável. [play] devolve uma nova posição.
 * Simples e suficiente para o uso do app (rastrear lances, validar e gerar SAN);
 * a busca pesada fica com o Stockfish.
 */
class Position(
    private val board: IntArray,
    val sideToMove: Side,
    /** bits: 1 = K, 2 = Q, 4 = k, 8 = q */
    val castling: Int,
    /** casa de en passant ou -1 */
    val epSquare: Int,
    val halfmoveClock: Int,
    val fullmoveNumber: Int,
) {
    init {
        require(board.size == 64)
    }

    operator fun get(sq: Int): Int = board[sq]

    fun boardCopy(): IntArray = board.copyOf()

    fun kingSquare(side: Side): Int {
        val k = Piece.of(Piece.KING, side)
        for (sq in 0 until 64) if (board[sq] == k) return sq
        return -1
    }

    fun inCheck(side: Side = sideToMove): Boolean {
        val k = kingSquare(side)
        return k >= 0 && isAttacked(k, side.opposite)
    }

    fun isAttacked(sq: Int, by: Side): Boolean = attackers(sq, by, stopAtFirst = true).isNotEmpty()

    /** Casas das peças de [by] que atacam [sq]. */
    fun attackers(sq: Int, by: Side, stopAtFirst: Boolean = false): List<Int> {
        val result = ArrayList<Int>(4)
        val f = Square.file(sq)
        val r = Square.rank(sq)
        val s = by.sign

        fun check(ff: Int, rr: Int, type: Int): Boolean {
            if (!Square.onBoard(ff, rr)) return false
            val from = Square.of(ff, rr)
            if (board[from] == type * s) {
                result += from
                return stopAtFirst
            }
            return false
        }

        // Peões: um peão branco ataca de baixo (rank - 1).
        val pr = r - s
        if (check(f - 1, pr, Piece.PAWN)) return result
        if (check(f + 1, pr, Piece.PAWN)) return result
        for ((df, dr) in KNIGHT_DELTAS) if (check(f + df, r + dr, Piece.KNIGHT)) return result
        for ((df, dr) in KING_DELTAS) if (check(f + df, r + dr, Piece.KING)) return result

        fun slide(dirs: Array<IntArray>, a: Int, b: Int): Boolean {
            for ((df, dr) in dirs) {
                var ff = f + df
                var rr = r + dr
                while (Square.onBoard(ff, rr)) {
                    val p = board[Square.of(ff, rr)]
                    if (p != 0) {
                        if (p == a * s || p == b * s) {
                            result += Square.of(ff, rr)
                            if (stopAtFirst) return true
                        }
                        break
                    }
                    ff += df; rr += dr
                }
            }
            return false
        }
        if (slide(ROOK_DIRS, Piece.ROOK, Piece.QUEEN)) return result
        slide(BISHOP_DIRS, Piece.BISHOP, Piece.QUEEN)
        return result
    }

    fun pseudoLegalMoves(): List<Move> {
        val moves = ArrayList<Move>(48)
        val us = sideToMove
        val s = us.sign
        for (from in 0 until 64) {
            val p = board[from]
            if (p == 0 || (p > 0) != (s > 0)) continue
            val f = Square.file(from)
            val r = Square.rank(from)
            when (Piece.type(p)) {
                Piece.PAWN -> genPawn(from, f, r, s, moves)
                Piece.KNIGHT -> genSteps(from, f, r, s, KNIGHT_DELTAS, moves)
                Piece.KING -> {
                    genSteps(from, f, r, s, KING_DELTAS, moves)
                    genCastling(from, us, moves)
                }
                Piece.BISHOP -> genSlides(from, f, r, s, BISHOP_DIRS, moves)
                Piece.ROOK -> genSlides(from, f, r, s, ROOK_DIRS, moves)
                Piece.QUEEN -> {
                    genSlides(from, f, r, s, BISHOP_DIRS, moves)
                    genSlides(from, f, r, s, ROOK_DIRS, moves)
                }
            }
        }
        return moves
    }

    fun legalMoves(): List<Move> {
        val us = sideToMove
        return pseudoLegalMoves().filter { m -> !play(m).inCheck(us) }
    }

    fun isLegal(move: Move): Boolean = legalMoves().contains(move)

    fun isCheckmate(): Boolean = inCheck() && legalMoves().isEmpty()
    fun isStalemate(): Boolean = !inCheck() && legalMoves().isEmpty()

    private fun genPawn(from: Int, f: Int, r: Int, s: Int, out: MutableList<Move>) {
        val r1 = r + s
        if (r1 !in 0..7) return
        val promoRank = if (s > 0) 7 else 0
        val startRank = if (s > 0) 1 else 6
        fun add(to: Int) {
            if (Square.rank(to) == promoRank) {
                for (t in PROMOTIONS) out += Move(from, to, t)
            } else out += Move(from, to)
        }
        val one = Square.of(f, r1)
        if (board[one] == 0) {
            add(one)
            if (r == startRank) {
                val two = Square.of(f, r + 2 * s)
                if (board[two] == 0) out += Move(from, two)
            }
        }
        for (df in intArrayOf(-1, 1)) {
            val ff = f + df
            if (ff !in 0..7) continue
            val to = Square.of(ff, r1)
            val t = board[to]
            if ((t != 0 && (t > 0) != (s > 0)) || to == epSquare) add(to)
        }
    }

    private fun genSteps(from: Int, f: Int, r: Int, s: Int, deltas: Array<IntArray>, out: MutableList<Move>) {
        for ((df, dr) in deltas) {
            val ff = f + df
            val rr = r + dr
            if (!Square.onBoard(ff, rr)) continue
            val to = Square.of(ff, rr)
            val t = board[to]
            if (t == 0 || (t > 0) != (s > 0)) out += Move(from, to)
        }
    }

    private fun genSlides(from: Int, f: Int, r: Int, s: Int, dirs: Array<IntArray>, out: MutableList<Move>) {
        for ((df, dr) in dirs) {
            var ff = f + df
            var rr = r + dr
            while (Square.onBoard(ff, rr)) {
                val to = Square.of(ff, rr)
                val t = board[to]
                if (t == 0) out += Move(from, to)
                else {
                    if ((t > 0) != (s > 0)) out += Move(from, to)
                    break
                }
                ff += df; rr += dr
            }
        }
    }

    private fun genCastling(from: Int, us: Side, out: MutableList<Move>) {
        val home = if (us == Side.WHITE) 4 else 60
        if (from != home) return
        val them = us.opposite
        val kingSide = if (us == Side.WHITE) 1 else 4
        val queenSide = if (us == Side.WHITE) 2 else 8
        val rook = Piece.of(Piece.ROOK, us)
        if (castling and kingSide != 0 && board[home + 3] == rook &&
            board[home + 1] == 0 && board[home + 2] == 0 &&
            !isAttacked(home, them) && !isAttacked(home + 1, them) && !isAttacked(home + 2, them)
        ) out += Move(home, home + 2)
        if (castling and queenSide != 0 && board[home - 4] == rook &&
            board[home - 1] == 0 && board[home - 2] == 0 && board[home - 3] == 0 &&
            !isAttacked(home, them) && !isAttacked(home - 1, them) && !isAttacked(home - 2, them)
        ) out += Move(home, home - 2)
    }

    /** Aplica um lance (assumido pseudo-legal) e devolve a nova posição. */
    fun play(move: Move): Position {
        val b = board.copyOf()
        val piece = b[move.from]
        require(piece != 0) { "não há peça em ${Square.name(move.from)}" }
        val type = Piece.type(piece)
        val s = if (piece > 0) 1 else -1
        var captured = b[move.to]

        if (type == Piece.PAWN && move.to == epSquare && captured == 0 &&
            Square.file(move.from) != Square.file(move.to)
        ) {
            val capSq = move.to - 8 * s
            captured = b[capSq]
            b[capSq] = 0
        }
        b[move.to] = if (move.promotion != 0) move.promotion * s else piece
        b[move.from] = 0

        if (type == Piece.KING && kotlin.math.abs(move.to - move.from) == 2) {
            if (move.to > move.from) { b[move.from + 1] = b[move.from + 3]; b[move.from + 3] = 0 }
            else { b[move.from - 1] = b[move.from - 4]; b[move.from - 4] = 0 }
        }

        val newCastling = castling and CASTLE_MASK[move.from] and CASTLE_MASK[move.to]
        val newEp = if (type == Piece.PAWN && kotlin.math.abs(move.to - move.from) == 16) {
            (move.from + move.to) / 2
        } else -1
        val newHalf = if (type == Piece.PAWN || captured != 0) 0 else halfmoveClock + 1
        val newFull = if (sideToMove == Side.BLACK) fullmoveNumber + 1 else fullmoveNumber
        return Position(b, sideToMove.opposite, newCastling, newEp, newHalf, newFull)
    }

    /** Peça capturada por [move] (considera en passant). */
    fun capturedBy(move: Move): Int {
        val p = board[move.from]
        if (Piece.type(p) == Piece.PAWN && move.to == epSquare && board[move.to] == 0 &&
            Square.file(move.from) != Square.file(move.to)
        ) return -p
        return board[move.to]
    }

    /** Ocupação por casa: 1 = peça branca, -1 = peça preta, 0 = vazia. */
    fun occupancy(): IntArray = IntArray(64) { Integer.signum(board[it]) }

    fun toFen(): String = buildString {
        for (r in 7 downTo 0) {
            var empty = 0
            for (f in 0..7) {
                val p = board[Square.of(f, r)]
                if (p == 0) empty++ else {
                    if (empty > 0) { append(empty); empty = 0 }
                    append(Piece.fenChar(p))
                }
            }
            if (empty > 0) append(empty)
            if (r > 0) append('/')
        }
        append(if (sideToMove == Side.WHITE) " w " else " b ")
        if (castling == 0) append('-') else {
            if (castling and 1 != 0) append('K')
            if (castling and 2 != 0) append('Q')
            if (castling and 4 != 0) append('k')
            if (castling and 8 != 0) append('q')
        }
        append(' ')
        append(if (epSquare >= 0) Square.name(epSquare) else "-")
        append(' ').append(halfmoveClock).append(' ').append(fullmoveNumber)
    }

    /** Chave para comparar posições (ignora contadores de lances). */
    fun key(): String = toFen().split(' ').take(4).joinToString(" ")

    override fun equals(other: Any?): Boolean = other is Position && other.toFen() == toFen()
    override fun hashCode(): Int = toFen().hashCode()
    override fun toString(): String = toFen()

    companion object {
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        fun start(): Position = fromFen(START_FEN)

        fun fromFen(fen: String): Position {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 4) { "FEN inválido: $fen" }
            val b = IntArray(64)
            val rows = parts[0].split('/')
            require(rows.size == 8) { "FEN inválido: $fen" }
            for ((i, row) in rows.withIndex()) {
                val r = 7 - i
                var f = 0
                for (c in row) {
                    if (c.isDigit()) f += c - '0' else {
                        require(f < 8) { "FEN inválido: $fen" }
                        b[Square.of(f, r)] = Piece.fromFenChar(c); f++
                    }
                }
                require(f == 8) { "FEN inválido: $fen" }
            }
            val side = when (parts[1]) { "w" -> Side.WHITE; "b" -> Side.BLACK; else -> error("FEN inválido: $fen") }
            var c = 0
            if ('K' in parts[2]) c = c or 1
            if ('Q' in parts[2]) c = c or 2
            if ('k' in parts[2]) c = c or 4
            if ('q' in parts[2]) c = c or 8
            val ep = if (parts[3] == "-") -1 else Square.parse(parts[3])
            val half = parts.getOrNull(4)?.toIntOrNull() ?: 0
            val full = parts.getOrNull(5)?.toIntOrNull() ?: 1
            return Position(b, side, c, ep, half, full)
        }

        /** Monta uma posição a partir de um tabuleiro, deduzindo roques possíveis pelas casas iniciais. */
        fun fromBoard(board: IntArray, sideToMove: Side): Position {
            var c = 0
            if (board[4] == Piece.KING) {
                if (board[7] == Piece.ROOK) c = c or 1
                if (board[0] == Piece.ROOK) c = c or 2
            }
            if (board[60] == -Piece.KING) {
                if (board[63] == -Piece.ROOK) c = c or 4
                if (board[56] == -Piece.ROOK) c = c or 8
            }
            return Position(board.copyOf(), sideToMove, c, -1, 0, 1)
        }

        private val PROMOTIONS = intArrayOf(Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT)
        internal val KNIGHT_DELTAS = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
            intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2),
        )
        internal val KING_DELTAS = arrayOf(
            intArrayOf(1, 0), intArrayOf(1, 1), intArrayOf(0, 1), intArrayOf(-1, 1),
            intArrayOf(-1, 0), intArrayOf(-1, -1), intArrayOf(0, -1), intArrayOf(1, -1),
        )
        internal val ROOK_DIRS = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))
        internal val BISHOP_DIRS = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))

        private val CASTLE_MASK = IntArray(64) { 15 }.also {
            it[0] = 15 and 2.inv(); it[4] = 15 and 3.inv(); it[7] = 15 and 1.inv()
            it[56] = 15 and 8.inv(); it[60] = 15 and 12.inv(); it[63] = 15 and 4.inv()
        }
    }
}
