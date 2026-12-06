package dev.chessmentor.core.session

import dev.chessmentor.core.chess.Game
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.engine.Analysis
import dev.chessmentor.core.engine.ChessEngine
import dev.chessmentor.core.engine.Score
import dev.chessmentor.core.engine.SearchLimit
import dev.chessmentor.core.hints.Advice
import dev.chessmentor.core.hints.Coach
import dev.chessmentor.core.review.GameReview
import dev.chessmentor.core.review.GameSummary
import dev.chessmentor.core.review.MoveClassifier
import dev.chessmentor.core.review.MoveReview
import dev.chessmentor.core.tracker.PositionTracker
import dev.chessmentor.core.tracker.Stabilizer
import dev.chessmentor.core.tracker.TrackResult
import dev.chessmentor.core.vision.BoardCheck
import dev.chessmentor.core.vision.BoardObservation
import dev.chessmentor.core.vision.BoardLocator
import dev.chessmentor.core.vision.BoardReader
import dev.chessmentor.core.vision.BoardRect
import dev.chessmentor.core.vision.ExclusionMask
import dev.chessmentor.core.vision.RgbFrame
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** Tudo que o overlay precisa para desenhar. Coordenadas do tabuleiro em pixels da CAPTURA. */
data class OverlayState(
    val board: BoardRect? = null,
    val whiteAtBottom: Boolean = true,
    val player: Side = Side.WHITE,
    val status: String? = null,
    val eval: Score? = null,
    val depth: Int = 0,
    val advice: Advice? = null,
    val lastReview: MoveReview? = null,
    val summary: GameSummary? = null,
    val moveCount: Int = 0,
    val paused: Boolean = false,
)

/**
 * Recebe quadros da tela (thread de visão) e mantém o estado da partida.
 * A engine roda numa thread própria; só a posição mais recente importa.
 */
class MentorSession(
    private val engineFactory: (FeatureSettings) -> ChessEngine,
    private val publish: (OverlayState) -> Unit,
    @Volatile var settings: FeatureSettings,
    private val log: (String) -> Unit = {},
) {
    private val locator = BoardLocator()
    private val reader = BoardReader()
    private val tracker = PositionTracker()
    private val stabilizer = Stabilizer(2)
    private val classifier = MoveClassifier()
    private val review = GameReview()

    private var rect: BoardRect? = null
    private var unexplained = 0
    @Volatile private var state = OverlayState(status = L.t("Looking for the board…", "Procurando o tabuleiro…", "Buscando el tablero…"))

    private val engineExec = Executors.newSingleThreadExecutor { r -> Thread(r, "engine").apply { isDaemon = true } }
    @Volatile private var engine: ChessEngine? = null
    private var engineKey: Pair<EngineSource, Int>? = null
    private val generation = AtomicInteger()
    private val gameId = AtomicInteger()
    /** "jogo:lance" -> análise mais recente daquela posição */
    private val analyses = ConcurrentHashMap<String, Analysis>()
    @Volatile var paused = false
        set(value) { field = value; update { it.copy(paused = value) } }

    // ---------------------------------------------------------------- visão (thread de visão)

    /**
     * Ligado enquanto algo NOSSO cobre o tabuleiro (a gaveta de opções): a leitura pausa
     * e o rastreio continua de onde parou quando ela fechar.
     */
    @Volatile var uiCoveringBoard = false

    fun onFrame(frame: RgbFrame, mask: ExclusionMask) {
        if (paused || uiCoveringBoard) return
        var r = rect
        val check = r?.let { locator.check(frame, it, mask) }
        if (check == BoardCheck.OCCLUDED) return
        if (check == BoardCheck.GONE && ++goneFrames < 3) return // animação/transição: espera confirmar
        if (check == BoardCheck.VISIBLE) goneFrames = 0
        if (r == null || check == BoardCheck.GONE) {
            r = locator.locate(frame, mask = mask)
            if (r == null) {
                // O tabuleiro sumiu (menu do app, outra tela). Guardamos a partida e
                // esperamos ele voltar; só o overlay some.
                if (rect != null) log("tabuleiro fora de vista (verificação: $check)")
                rect = null
                stabilizer.reset()
                update { it.copy(board = null, status = if (reader.calibrated) null else L.t("Looking for the board…", "Procurando o tabuleiro…", "Buscando el tablero…")) }
                return
            }
            if (r != rect) log("tabuleiro em $r")
            rect = r
            goneFrames = 0
            stabilizer.reset()
        }
        if (!reader.calibrated) {
            if (reader.calibrateFromStart(frame, r, mask)) {
                startNewGame()
            } else {
                update { it.copy(board = r, status = L.t("Start a new game to calibrate (starting position).", "Comece uma partida nova para calibrar (posição inicial).", "Empieza una partida nueva para calibrar (posición inicial).")) }
            }
            return
        }
        val obs = reader.observe(frame, r, mask)
        lastObservation = obs
        // Menu do app com fundo escurecido por cima do tabuleiro: ignorar o quadro.
        if (obs.dimmed) return
        val stable = stabilizer.offer(obs, obs.key())
        if (stable == null) {
            if (state.board != r) update { it.copy(board = r) }
            return
        }
        var res = tracker.update(stable.occupancy, stable.highlighted)
        if (res == TrackResult.Unexplained && lastDeepKey != obs.key()) {
            // Talvez vários lances tenham acontecido com o tabuleiro coberto (menu aberto):
            // busca mais funda, uma vez por observação.
            lastDeepKey = obs.key()
            res = tracker.update(stable.occupancy, stable.highlighted, maxDepth = 3)
        }
        when (res) {
            is TrackResult.Moved -> {
                log("lances deduzidos: ${res.moves.joinToString { it.uci() }}")
                unexplained = 0
                onPositionChanged(res.moves.size)
            }
            TrackResult.NewGame -> {
                reader.calibrateFromStart(frame, r, mask)
                startNewGame()
            }
            TrackResult.Unexplained -> {
                if (++unexplained >= 6) {
                    update { it.copy(board = r, status = L.t("I lost track of the game. Start a new one or tap Recalibrate.", "Perdi o fio da partida. Comece uma nova ou toque em Recalibrar.", "Perdí el hilo de la partida. Empieza una nueva o toca Recalibrar.")) }
                }
            }
            TrackResult.Unchanged -> {
                if (unexplained > 0) { unexplained = 0; update { it.copy(board = r, status = null) } }
                else if (state.board != r) update { it.copy(board = r) }
            }
        }
    }

    private var lastDeepKey: String? = null
    private var goneFrames = 0

    /** Última leitura do tabuleiro (diagnóstico). */
    @Volatile var lastObservation: BoardObservation? = null
        private set

    /** Posição que o rastreador acredita estar na tela (para diagnóstico e testes). */
    val trackedFen: String get() = tracker.position.toFen()
    val currentState: OverlayState get() = state

    fun recalibrate() {
        rect = null
        reader.resetCalibration()
        tracker.reset()
        stabilizer.reset()
        emit(OverlayState(status = L.t("Recalibrating: go back to the starting position.", "Recalibrando: volte à posição inicial.", "Recalibrando: vuelve a la posición inicial.")))
    }

    fun pgn(): String = tracker.game.toPgn(
        headers = mapOf(
            "White" to if (player() == Side.WHITE) L.t("Me", "Eu", "Yo") else "Bot",
            "Black" to if (player() == Side.BLACK) L.t("Me", "Eu", "Yo") else "Bot",
        ),
    )

    private fun player(): Side = when (settings.playerSide) {
        PlayerSide.WHITE -> Side.WHITE
        PlayerSide.BLACK -> Side.BLACK
        PlayerSide.AUTO -> if (reader.whiteAtBottom) Side.WHITE else Side.BLACK
    }

    private fun startNewGame() {
        tracker.reset()
        synchronized(review) { review.clear() }
        analyses.clear()
        gameId.incrementAndGet()
        unexplained = 0
        engineExec.execute { runCatching { engine?.newGame() } }
        emit(
            OverlayState(
                board = rect, whiteAtBottom = reader.whiteAtBottom, player = player(),
                status = L.t("Game detected. Good luck!", "Partida detectada. Boa sorte!", "Partida detectada. ¡Buena suerte!"), paused = paused,
            ),
        )
        onPositionChanged(0)
    }

    // ---------------------------------------------------------------- engine (thread da engine)

    private fun onPositionChanged(newMoves: Int) {
        val snapshot = Game(tracker.game.initial).also { g -> tracker.game.moves.forEach { g.play(it) } }
        val gen = generation.incrementAndGet()
        val gid = gameId.get()
        engine?.stop()
        val advice = advise(snapshot, null)
        update {
            it.copy(
                board = rect, whiteAtBottom = reader.whiteAtBottom, player = player(), status = null,
                moveCount = snapshot.moves.size, advice = advice,
            )
        }
        engineExec.execute { analyzeLatest(gen, gid, snapshot, newMoves) }
    }

    private fun analyzeLatest(gen: Int, gid: Int, game: Game, newMoves: Int) {
        if (gen != generation.get()) return
        val eng = ensureEngine() ?: return
        val s = settings
        val n = game.moves.size
        try {
            // Posições "puladas" (o bot respondeu entre dois quadros): análise rápida para poder classificar.
            for (ply in (n - newMoves).coerceAtLeast(0) until n) {
                if (analyses.containsKey(key(gid, ply))) continue
                val a = eng.analyze(game.positions[ply].toFen(), SearchLimit.MoveTime(250), s.multiPv)
                if (gen != generation.get()) return
                analyses[key(gid, ply)] = a
                classify(gid, game, ply)
            }
            eng.analyze(game.current.toFen(), SearchLimit.MoveTime(s.thinkTimeMs.toLong()), s.multiPv) { a ->
                if (gen != generation.get()) return@analyze
                analyses[key(gid, n)] = a
                classify(gid, game, n)
                val advice = advise(game, a)
                val summary = synchronized(review) { review.summary() }
                update { it.copy(eval = a.best?.score, depth = a.depth, advice = advice, summary = summary) }
            }
        } catch (e: Exception) {
            log("falha na engine: $e")
            closeEngine()
            update { it.copy(status = L.t("Engine unavailable: ${e.message}", "Engine indisponível: ${e.message}", "Motor no disponible: ${e.message}")) }
        }
    }

    private fun classify(gid: Int, game: Game, ply: Int) {
        val s = settings
        if (!s.classifyMoves || ply == 0) return
        val before = analyses[key(gid, ply - 1)] ?: return
        val after = analyses[key(gid, ply)] ?: return
        if (!after.complete && after.depth < 10) return
        val pos = game.positions[ply - 1]
        if (!s.classifyOpponent && pos.sideToMove != player()) return
        val r = classifier.classify(pos, game.moves[ply - 1], before, after, ply, game.moves.take(ply - 1))
        val summary = synchronized(review) { review.add(r); review.summary() }
        synchronized(lock) { state = state.copy(lastReview = r, summary = summary) }
    }

    private fun advise(game: Game, a: Analysis?): Advice? {
        val s = settings
        return Coach.advise(game.current, player(), a, s.hintLevel, s.arrows, s.threatAlerts)
            .let { if (s.coachMessages) it else it.copy(message = null) }
    }

    private fun ensureEngine(): ChessEngine? {
        val s = settings
        val k = s.engineSource to s.threads
        if (engine != null && engineKey == k) return engine
        closeEngine()
        return runCatching { engineFactory(s) }
            .onSuccess { engine = it; engineKey = k; log("engine: ${it.name}") }
            .onFailure { e -> update { it.copy(status = L.t("Could not start the engine: ${e.message}", "Não consegui iniciar a engine: ${e.message}", "No pude iniciar el motor: ${e.message}")) } }
            .getOrNull()
    }

    private fun closeEngine() {
        runCatching { engine?.close() }
        engine = null
        engineKey = null
    }

    /** Chamado quando as opções mudam: reanalisa a posição atual com a configuração nova. */
    fun onSettingsChanged(new: FeatureSettings) {
        settings = new
        engine?.stop()
        if (reader.calibrated) onPositionChanged(0)
    }

    fun shutdown() {
        generation.incrementAndGet()
        engine?.stop()
        engineExec.execute { closeEngine() }
        engineExec.shutdown()
    }

    private fun key(gid: Int, ply: Int) = "$gid:$ply"

    private val lock = Any()

    private fun emit(s: OverlayState) = update { s }

    /** Atualiza o estado de forma atômica (visão e engine escrevem em threads diferentes). */
    private fun update(f: (OverlayState) -> OverlayState) {
        val s = synchronized(lock) { f(state).also { state = it } }
        publish(s)
    }
}
