package dev.chessmentor.core.engine

import dev.chessmentor.core.chess.Position
import java.io.BufferedWriter
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Any analysis source: local Stockfish, another UCI engine or a remote API. */
interface ChessEngine : AutoCloseable {
    val name: String
    fun newGame() {}

    /**
     * Blocking analysis. [onUpdate] receives partial results, so the evaluation bar
     * can update as it goes. Can be interrupted with [stop].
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

/** Engine that speaks UCI over streams (local process, socket, etc.). */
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

    /** Sends "isready" and discards everything until "readyok". */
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
            // Emit when the main line finishes a new depth.
            if (info.multipv == multiPv.coerceAtMost(byPv.size) && depth != lastEmittedDepth) {
                lastEmittedDepth = depth
                onUpdate(Analysis(fen, depth, byPv.values.toList(), byPv[1]?.bestMove, false))
            }
        }
        @Suppress("UNREACHABLE_CODE")
        error("unreachable")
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
        val l = lines.poll(timeout, TimeUnit.MILLISECONDS) ?: throw EngineException("engine did not respond")
        if (l === EOF) {
            lines.put(EOF)
            throw EngineException("engine exited")
        }
        return l
    }

    private inline fun waitFor(predicate: (String) -> Boolean) {
        while (true) if (predicate(next())) return
    }

    companion object {
        private val EOF = String(charArrayOf('\u0000'))

        /** Starts a UCI executable (e.g. the Stockfish binary). */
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
