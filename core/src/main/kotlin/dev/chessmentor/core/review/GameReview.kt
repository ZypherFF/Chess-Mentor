package dev.chessmentor.core.review

import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.i18n.L

/**
 * Livro de aberturas mínimo: prefixos de sequências conhecidas (em UCI).
 * Um lance é "Teoria" se a sequência até ele é prefixo de alguma linha.
 * Pode ser substituído por um livro maior (ex.: base ECO em TSV) na fase de aberturas.
 */
class OpeningBook(lines: Map<String, String>) {
    /** prefixo UCI -> nomes das aberturas que passam por ele */
    private val prefixes = HashMap<String, MutableSet<String>>()

    init {
        for ((seq, name) in lines) {
            val moves = seq.split(' ').filter { it.isNotBlank() }
            for (i in 1..moves.size) prefixes.getOrPut(moves.take(i).joinToString(" ")) { mutableSetOf() } += name
        }
    }

    fun contains(moves: List<Move>): Boolean = moves.isNotEmpty() && key(moves) in prefixes

    /** Nome da abertura: o prefixo mais longo da partida que leva a uma única abertura. */
    fun name(moves: List<Move>): String? {
        for (n in moves.size downTo 1) {
            val names = prefixes[key(moves.take(n))] ?: continue
            if (names.size == 1) return localize(names.first())
        }
        return null
    }

    /** Nomes canônicos (inglês) -> (português, espanhol). */
    private val LOCAL = mapOf(
        "Ruy Lopez" to ("Ruy Lopez" to "Ruy López"),
        "Italian Game (Giuoco Piano)" to ("Italiana (Giuoco Piano)" to "Italiana (Giuoco Piano)"),
        "Italian: Two Knights" to ("Italiana: Dois Cavalos" to "Italiana: Dos Caballos"),
        "Scotch Game" to ("Escocesa" to "Escocesa"),
        "Petrov" to ("Petrov" to "Petrov"),
        "King's Gambit" to ("Gambito do Rei" to "Gambito de Rey"),
        "Vienna Game" to ("Vienense" to "Vienesa"),
        "Sicilian Najdorf" to ("Siciliana Najdorf" to "Siciliana Najdorf"),
        "Sicilian Classical" to ("Siciliana Clássica" to "Siciliana Clásica"),
        "Sicilian Paulsen" to ("Siciliana Paulsen" to "Siciliana Paulsen"),
        "Closed Sicilian" to ("Siciliana Fechada" to "Siciliana Cerrada"),
        "Sicilian Alapin" to ("Siciliana Alapin" to "Siciliana Alapin"),
        "French Defense" to ("Francesa" to "Francesa"),
        "French: Advance" to ("Francesa: Avanço" to "Francesa: Avance"),
        "Caro-Kann" to ("Caro-Kann" to "Caro-Kann"),
        "Caro-Kann: Advance" to ("Caro-Kann: Avanço" to "Caro-Kann: Avance"),
        "Scandinavian" to ("Escandinava" to "Escandinava"),
        "Alekhine" to ("Alekhine" to "Alekhine"),
        "Pirc" to ("Pirc" to "Pirc"),
        "Queen's Gambit Declined" to ("Gambito da Dama Recusado" to "Gambito de Dama Rehusado"),
        "Queen's Gambit Accepted" to ("Gambito da Dama Aceito" to "Gambito de Dama Aceptado"),
        "Slav" to ("Eslava" to "Eslava"),
        "London System" to ("Londres" to "Londres"),
        "King's Indian" to ("Índia do Rei" to "India de Rey"),
        "Nimzo-Indian" to ("Nimzo-Índia" to "Nimzo-India"),
        "Queen's Indian" to ("Índia da Dama" to "India de Dama"),
        "Grünfeld" to ("Grünfeld" to "Grünfeld"),
        "Dutch" to ("Holandesa" to "Holandesa"),
        "English" to ("Inglesa" to "Inglesa"),
        "Réti" to ("Réti" to "Réti"),
    )

    private fun localize(name: String): String = LOCAL[name]?.let { (pt, es) -> L.t(name, pt, es) } ?: name

    private fun key(moves: List<Move>) = moves.joinToString(" ") { it.uci() }

    companion object {
        val DEFAULT = OpeningBook(
            mapOf(
                "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1" to "Ruy Lopez",
                "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6" to "Italian Game (Giuoco Piano)",
                "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3" to "Italian: Two Knights",
                "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4" to "Scotch Game",
                "e2e4 e7e5 g1f3 g8f6 f3e5 d7d6 e5f3 f6e4" to "Petrov",
                "e2e4 e7e5 f2f4 e5f4" to "King's Gambit",
                "e2e4 e7e5 b1c3 g8f6" to "Vienna Game",
                "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6" to "Sicilian Najdorf",
                "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g8f6 b1c3" to "Sicilian Classical",
                "e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4" to "Sicilian Paulsen",
                "e2e4 c7c5 b1c3 b8c6 g2g3" to "Closed Sicilian",
                "e2e4 c7c5 c2c3 g8f6 e4e5 f6d5" to "Sicilian Alapin",
                "e2e4 e7e6 d2d4 d7d5 b1c3 g8f6" to "French Defense",
                "e2e4 e7e6 d2d4 d7d5 e4e5 c7c5 c2c3" to "French: Advance",
                "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4" to "Caro-Kann",
                "e2e4 c7c6 d2d4 d7d5 e4e5 c8f5" to "Caro-Kann: Advance",
                "e2e4 d7d5 e4d5 d8d5 b1c3 d5a5" to "Scandinavian",
                "e2e4 g8f6 e4e5 f6d5 d2d4 d7d6" to "Alekhine",
                "e2e4 d7d6 d2d4 g8f6 b1c3 g7g6" to "Pirc",
                "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6" to "Queen's Gambit Declined",
                "d2d4 d7d5 c2c4 d5c4 g1f3 g8f6" to "Queen's Gambit Accepted",
                "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6" to "Slav",
                "d2d4 d7d5 c1f4 g8f6 e2e3" to "London System",
                "d2d4 g8f6 c1f4 d7d5 e2e3" to "London System",
                "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6" to "King's Indian",
                "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4" to "Nimzo-Indian",
                "d2d4 g8f6 c2c4 e7e6 g1f3 b7b6" to "Queen's Indian",
                "d2d4 g8f6 c2c4 g7g6 b1c3 d7d5" to "Grünfeld",
                "d2d4 f7f5 g2g3 g8f6 f1g2" to "Dutch",
                "c2c4 e7e5 b1c3 g8f6 g1f3" to "English",
                "c2c4 g8f6 b1c3 e7e6" to "English",
                "g1f3 d7d5 g2g3 g8f6 f1g2" to "Réti",
            ),
        )
    }
}

data class GameSummary(
    val accuracyWhite: Double,
    val accuracyBlack: Double,
    val countsWhite: Map<MoveClass, Int>,
    val countsBlack: Map<MoveClass, Int>,
    val opening: String?,
)

/** Agrega as revisões lance a lance de uma partida. */
class GameReview(private val book: OpeningBook = OpeningBook.DEFAULT) {
    private val _moves = mutableListOf<MoveReview>()
    val moves: List<MoveReview> get() = _moves

    fun add(review: MoveReview) {
        _moves.removeAll { it.ply == review.ply }
        _moves += review
        _moves.sortBy { it.ply }
    }

    fun clear() = _moves.clear()

    fun summary(): GameSummary {
        fun acc(side: Side): Double {
            val xs = _moves.filter { it.side == side }.map { it.accuracy }
            if (xs.isEmpty()) return 0.0
            // Média entre aritmética e harmônica: pune erros graves mais que a média simples.
            val arithmetic = xs.average()
            val harmonic = xs.size / xs.sumOf { 1.0 / it.coerceAtLeast(1.0) }
            return (arithmetic + harmonic) / 2
        }
        fun counts(side: Side) = _moves.filter { it.side == side }.groupingBy { it.classification }.eachCount()
        return GameSummary(
            acc(Side.WHITE), acc(Side.BLACK), counts(Side.WHITE), counts(Side.BLACK),
            book.name(_moves.map { it.move }),
        )
    }
}
