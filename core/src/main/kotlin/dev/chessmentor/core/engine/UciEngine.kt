package dev.chessmentor.core.engine

import dev.chessmentor.core.chess.Position
import java.io.BufferedWriter
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Qualquer fonte de análise: Stockfish local, outra engine UCI ou uma API remota. */
interface ChessEngine : AutoCloseable {
    val name: String
    fun newGame() {}

    /**
     * Analisa a posição de forma bloqueante. [onUpdate] recebe resultados parciais
     * (útil para a barra de avaliação ir se atualizando). Pode ser interrompida com [stop].
     */
    fun analyze(
        fen: String,
        limit: SearchLimit,
        multiPv: Int = 1,
        onUpdate: (Analysis) -> Unit = {},
    ): Analysis

    fun stop() {}
    override fun close() {}
}

class EngineException(message: String) : RuntimeException(message)

/** Engine que fala UCI por streams (processo local, socket, etc.). */
class UciEngine(
    input: InputStream,
    output: OutputStream,
    private val onClose: () -> Unit = {},
    private val timeoutMs: Long = 10_000,
) : ChessEngine {
    private val writer: BufferedWriter = output.bufferedWriter()
    private val lines = LinkedBlockingQueue<String>()
    private val searchLock = Any()
    private var currentMultiPv = -1
    @Volatile private var closed = false

    override var name: String = "UCI engine"
        private set

    init {
        val reader = input.bufferedReader()
        Thread({
            try {
                while (true) {
                    val l = reader.readLine() ?: break
                    lines.put(l)
                }
            } catch (_: Exception) {
            } finally {
                lines.put(EOF)
            }
        }, "uci-reader").apply { isDaemon = true }.start()

        send("uci")
        waitFor { l ->
            if (l.startsWith("id name ")) name = l.removePrefix("id name ").trim()
            l == "uciok"
        }
        sync()
    }

    fun send(command: String) {
        synchronized(writer) {
            if (closed) return
            writer.write(command)
            writer.newLine()
            writer.flush()
        }
    }

    fun setOption(name: String, value: Any) {
        send("setoption name $name value $value")
        sync()
    }

    /** Envia "isready" e descarta tudo até "readyok". */
    fun sync() {
        send("isready")
        waitFor { it == "readyok" }
    }

    override fun newGame() {
        synchronized(searchLock) {
            send("ucinewgame")
            sync()
        }
    }

    override fun analyze(
        fen: String,
        limit: SearchLimit,
        multiPv: Int,
        onUpdate: (Analysis) -> Unit,
    ): Analysis = synchronized(searchLock) {
        val side = Position.fromFen(fen).sideToMove
        if (multiPv != currentMultiPv) {
            send("setoption name MultiPV value $multiPv")
            currentMultiPv = multiPv
        }
        sync()
        send("position fen $fen")
        send(limit.goCommand())

        val byPv = sortedMapOf<Int, PvLine>()
        var depth = 0
        var lastEmittedDepth = -1
        while (true) {
            val l = next(timeoutFor(limit))
            val best = UciParser.parseBestMove(l)
            if (l.startsWith("bestmove")) {
                val result = Analysis(fen, depth, byPv.values.toList(), best ?: byPv[1]?.bestMove, true)
                onUpdate(result)
                return result
            }
            val info = UciParser.parseInfo(l) ?: continue
            if (info.isBound) continue
            if (info.multipv == 1 && info.depth > depth) depth = info.depth
            byPv[info.multipv] = PvLine(info.multipv, info.depth, info.score!!.forSide(side), info.pv)
            // Emite quando a linha principal termina uma nova profundidade.
            if (info.multipv == multiPv.coerceAtMost(byPv.size) && depth != lastEmittedDepth) {
                lastEmittedDepth = depth
                onUpdate(Analysis(fen, depth, byPv.values.toList(), byPv[1]?.bestMove, false))
            }
        }
        @Suppress("UNREACHABLE_CODE")
        error("inalcançável")
    }

    override fun stop() = send("stop")

    override fun close() {
        if (closed) return
        runCatching { send("quit") }
        closed = true
        runCatching { writer.close() }
        onClose()
    }

    private fun timeoutFor(limit: SearchLimit): Long = when (limit) {
        is SearchLimit.MoveTime -> limit.millis + timeoutMs
        else -> 5 * 60_000L
    }

    private fun next(timeout: Long = timeoutMs): String {
        val l = lines.poll(timeout, TimeUnit.MILLISECONDS) ?: throw EngineException("engine não respondeu")
        if (l === EOF) {
            lines.put(EOF)
            throw EngineException("engine encerrou")
        }
        return l
    }

    private inline fun waitFor(predicate: (String) -> Boolean) {
        while (true) if (predicate(next())) return
    }

    companion object {
        private val EOF = String(charArrayOf('\u0000'))

        /** Inicia um executável UCI (ex.: o binário do Stockfish). */
        fun launch(executable: File, options: Map<String, Any> = emptyMap()): UciEngine {
            val proc = ProcessBuilder(executable.absolutePath).redirectErrorStream(true).start()
            val engine = UciEngine(proc.inputStream, proc.outputStream, onClose = {
                if (!proc.waitFor(1, TimeUnit.SECONDS)) proc.destroy()
            })
            for ((k, v) in options) engine.setOption(k, v)
            return engine
        }
    }
}
