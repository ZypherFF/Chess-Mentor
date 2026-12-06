package dev.chessmentor.app

import dev.chessmentor.core.session.EngineSource
import dev.chessmentor.core.session.FeatureSettings
import android.content.Context
import dev.chessmentor.core.chess.Move
import dev.chessmentor.core.engine.Analysis
import dev.chessmentor.core.engine.ChessEngine
import dev.chessmentor.core.engine.PvLine
import dev.chessmentor.core.engine.Score
import dev.chessmentor.core.engine.SearchLimit
import dev.chessmentor.core.engine.UciEngine
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object Engines {
    /** Binário do Stockfish empacotado como libstockfish.so (ver scripts/fetch-stockfish.sh). */
    fun stockfishBinary(context: Context): File =
        File(context.applicationInfo.nativeLibraryDir, "libstockfish.so")

    fun create(context: Context, settings: FeatureSettings): ChessEngine {
        if (settings.engineSource == EngineSource.LOCAL) {
            val bin = stockfishBinary(context)
            if (bin.exists()) {
                return UciEngine.launch(bin, mapOf("Threads" to settings.threads, "Hash" to 64))
            }
        }
        return RemoteApiEngine()
    }
}

/**
 * Engine remota via chess-api.com (Stockfish em servidor). Útil em aparelhos fracos ou
 * sem o binário local. Retorna só a linha principal; sem análise parcial.
 */
class RemoteApiEngine(
    private val endpoint: String = "https://chess-api.com/v1",
) : ChessEngine {
    override val name: String = "chess-api.com"

    override fun analyze(fen: String, limit: SearchLimit, multiPv: Int, onUpdate: (Analysis) -> Unit): Analysis {
        val depth = when (limit) {
            is SearchLimit.Depth -> limit.depth
            is SearchLimit.MoveTime -> if (limit.millis >= 1500) 16 else 12
            is SearchLimit.Nodes -> 12
        }.coerceAtMost(18)
        val body = JSONObject().put("fen", fen).put("depth", depth).put("variants", multiPv.coerceIn(1, 5))
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5000
            readTimeout = 15000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            val moveText = json.optString("move", json.optString("lan", ""))
            val move = runCatching { Move.parseUci(moveText) }.getOrNull()
            val score: Score = if (!json.isNull("mate") && json.has("mate")) {
                // A API informa o mate do ponto de vista das brancas.
                Score.Mate(json.getInt("mate"))
            } else {
                Score.Cp((json.optDouble("eval", 0.0) * 100).toInt())
            }
            val pv = mutableListOf<Move>()
            json.optJSONArray("continuationArr")?.let { arr ->
                for (i in 0 until arr.length()) runCatching { pv += Move.parseUci(arr.getString(i)) }
            }
            if (move != null && pv.firstOrNull() != move) pv.add(0, move)
            val d = json.optInt("depth", depth)
            val result = Analysis(fen, d, if (move != null) listOf(PvLine(1, d, score, pv)) else emptyList(), move, true)
            onUpdate(result)
            return result
        } finally {
            conn.disconnect()
        }
    }
}
