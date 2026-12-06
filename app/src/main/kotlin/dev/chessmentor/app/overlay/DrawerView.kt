package dev.chessmentor.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.hints.HintLevel
import dev.chessmentor.core.review.MoveClass
import dev.chessmentor.core.session.EngineSource
import dev.chessmentor.core.session.FeatureSettings
import dev.chessmentor.core.session.OverlayState
import dev.chessmentor.core.session.PlayerSide
import dev.chessmentor.core.style.ColorMath
import dev.chessmentor.core.style.ColorSlot
import dev.chessmentor.core.style.StyleSettings
import dev.chessmentor.core.style.ThemePresets
import java.util.Locale

/** Ações da gaveta que não são opções. */
enum class DrawerAction { COPY_PGN, RECALIBRATE, TOGGLE_PAUSE, CLOSE_DRAWER, STOP }

/**
 * Gaveta de opções aberta pelo botão flutuante. Cada recurso pode ser ligado/desligado;
 * o padrão fica a critério do jogador (salvo entre sessões). As cores seguem o tema escolhido.
 */
@SuppressLint("UseSwitchCompatOrMaterialCode", "SetTextI18n", "ViewConstructor")
class DrawerView(
    context: Context,
    private var settings: FeatureSettings,
    private var style: StyleSettings,
    private val onSettings: (FeatureSettings) -> Unit,
    private val onStyle: (StyleSettings) -> Unit,
    private val onAction: (DrawerAction) -> Unit,
) : ScrollView(context) {
    private val d = resources.displayMetrics.density
    private lateinit var column: LinearLayout
    private lateinit var status: TextView
    private lateinit var summary: TextView
    private lateinit var pauseButton: Button
    private var lastState = OverlayState()

    private val bg get() = style.color(ColorSlot.DRAWER_BG)
    private val fg get() = style.color(ColorSlot.DRAWER_TEXT)
    private val muted get() = style.color(ColorSlot.DRAWER_MUTED)
    private val accent get() = style.color(ColorSlot.DRAWER_ACCENT)
    private val buttonColor get() = style.color(ColorSlot.DRAWER_BUTTON)

    init { build() }

    /** Troca o estilo (cores) e reconstrói a gaveta preservando a rolagem. */
    fun setStyle(s: StyleSettings) {
        style = s
        post {
            val y = scrollY
            build()
            render(lastState)
            scrollTo(0, y)
        }
    }

    private fun build() {
        removeAllViews()
        background = GradientDrawable().apply {
            setColor(ColorMath.scaleAlpha(bg, 0.96f * style.overlayOpacity.coerceAtLeast(0.7f)))
            cornerRadius = 18 * d
        }
        column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(16))
        }
        status = label("", 13f, muted)
        summary = label("", 13f, fg)
        addView(column)

        val header = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(label("♞ Chess Mentor", 18f, fg, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(smallButton("✕") { onAction(DrawerAction.CLOSE_DRAWER) })
        column.addView(header)
        column.addView(status)
        column.addView(label(L.t("Board reading pauses while this drawer is open.", "A leitura do tabuleiro pausa enquanto esta gaveta está aberta.", "La lectura del tablero se pausa mientras este cajón está abierto."), 12f, muted))
        column.addView(summary)

        section(L.t("Live analysis", "Análise em tempo real", "Análisis en tiempo real"))
        switch(L.t("Evaluation bar", "Barra de avaliação", "Barra de evaluación"), { it.evalBar }) { s, v -> s.copy(evalBar = v) }
        cycler(L.t("Hint level", "Nível de dica", "Nivel de pista"), HintLevel.entries, { it.hintLevel }, { it.label }) { s, v -> s.copy(hintLevel = v) }
        cycler(L.t("Best-move arrows", "Setas de melhores lances", "Flechas de mejores jugadas"), listOf(1, 2, 3), { it.arrows }, { "$it" }) { s, v -> s.copy(arrows = v) }
        switch(L.t("Threat alerts (hanging pieces)", "Alertas de ameaça (peças penduradas)", "Alertas de amenaza (piezas colgadas)"), { it.threatAlerts }) { s, v -> s.copy(threatAlerts = v) }
        switch(L.t("Coach messages", "Mensagens do treinador", "Mensajes del entrenador"), { it.coachMessages }) { s, v -> s.copy(coachMessages = v) }

        section(L.t("Move rating", "Classificação de lances", "Clasificación de jugadas"))
        switch(L.t("Rate my moves", "Classificar meus lances", "Clasificar mis jugadas"), { it.classifyMoves }) { s, v -> s.copy(classifyMoves = v) }
        switch(L.t("Rate the bot's moves too", "Classificar lances do bot também", "Clasificar también las jugadas del bot"), { it.classifyOpponent }) { s, v -> s.copy(classifyOpponent = v) }

        section(L.t("Style", "Estilo", "Estilo"))
        val ids = ThemePresets.ALL.map { it.id }
        cycler(L.t("Theme", "Tema", "Tema"), ids, { style.themeId }, { id -> ThemePresets.byId(id).let { "${it.emoji} ${it.name}" } }, styleMode = true) { _, id ->
            settings
        }
        styleSwitch(L.t("Animations", "Animações", "Animaciones")) { style.anim.enabled }
        column.addView(label(L.t("Colors, arrows and animations in detail: open the Chess Mentor app › Style and animations.", "Cores, setas e animações em detalhe: abra o app Chess Mentor › Estilo e animações.", "Colores, flechas y animaciones en detalle: abre la app Chess Mentor › Estilo y animaciones."), 12f, muted))

        section("Engine")
        cycler(L.t("Source", "Fonte", "Fuente"), EngineSource.entries, { it.engineSource }, { it.label }) { s, v -> s.copy(engineSource = v) }
        cycler(L.t("Time per move", "Tempo por lance", "Tiempo por jugada"), listOf(500, 1000, 2000, 4000), { it.thinkTimeMs }, { String.format(Locale.US, "%.1f s", it / 1000.0) }) { s, v -> s.copy(thinkTimeMs = v) }
        cycler("Threads", listOf(1, 2, 4), { it.threads }, { "$it" }) { s, v -> s.copy(threads = v) }
        cycler(L.t("My side", "Meu lado", "Mi lado"), PlayerSide.entries, { it.playerSide }, { it.label }) { s, v -> s.copy(playerSide = v) }
        cycler(L.t("Captures per second", "Capturas por segundo", "Capturas por segundo"), listOf(2, 3, 5), { it.captureFps }, { "$it" }) { s, v -> s.copy(captureFps = v) }

        section(L.t("Coming soon", "Em breve", "Próximamente"))
        for (name in listOf(
            L.t("Virtual assistant with a personality you choose (Supportive, Cheerful, Melancholic, Grumpy…)", "Assistente virtual com a personalidade que você escolher (Suportivo, Alegre, Melancólico, Chato…)", "Asistente virtual con la personalidad que elijas (Comprensivo, Alegre, Melancólico, Gruñón…)"),
            L.t("Natural-language move explanations", "Explicações dos lances em linguagem natural", "Explicaciones de las jugadas en lenguaje natural"),
            L.t("Import Chess.com history", "Importar histórico do Chess.com", "Importar historial de Chess.com"),
            L.t("Weakness profile", "Perfil de fraquezas", "Perfil de debilidades"),
            L.t("Puzzles from your own mistakes", "Quebra-cabeças com os seus erros", "Problemas con tus propios errores"),
            L.t("Opening journal", "Diário de aberturas", "Diario de aperturas"),
            L.t("Clock usage analysis", "Análise do uso do relógio", "Análisis del uso del reloj"),
            L.t("Human-like bots (Maia)", "Bots com estilo humano (Maia)", "Bots con estilo humano (Maia)"),
        )) {
            column.addView(Switch(context).apply {
                text = name; isEnabled = false; setTextColor(muted); textSize = 14f
                setPadding(0, dp(4), 0, dp(4))
            })
        }

        section(L.t("Actions", "Ações", "Acciones"))
        val actions = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(smallButton(L.t("Copy PGN", "Copiar PGN", "Copiar PGN")) { onAction(DrawerAction.COPY_PGN) })
        actions.addView(smallButton(L.t("Recalibrate", "Recalibrar", "Recalibrar")) { onAction(DrawerAction.RECALIBRATE) })
        pauseButton = smallButton(L.t("Pause", "Pausar", "Pausar")) { onAction(DrawerAction.TOGGLE_PAUSE) }
        actions.addView(pauseButton)
        column.addView(actions)
        column.addView(smallButton(L.t("Stop Chess Mentor", "Encerrar Chess Mentor", "Cerrar Chess Mentor")) { onAction(DrawerAction.STOP) })
    }

    fun render(state: OverlayState) {
        lastState = state
        status.text = state.status ?: if (state.board == null) L.t("Looking for the board…", "Procurando o tabuleiro…", "Buscando el tablero…") else L.t("Following the game (${state.moveCount} moves)", "Acompanhando a partida (${state.moveCount} lances)", "Siguiendo la partida (${state.moveCount} jugadas)")
        pauseButton.text = if (state.paused) L.t("Resume", "Retomar", "Reanudar") else L.t("Pause", "Pausar", "Pausar")
        val s = state.summary
        summary.text = if (s == null || (s.countsWhite.isEmpty() && s.countsBlack.isEmpty())) "" else buildString {
            val mine = if (state.player == Side.WHITE) s.accuracyWhite else s.accuracyBlack
            val bot = if (state.player == Side.WHITE) s.accuracyBlack else s.accuracyWhite
            append(String.format(Locale.US, L.t("Accuracy — you: %.1f%%", "Precisão — você: %.1f%%", "Precisión — tú: %.1f%%"), mine))
            if (bot > 0) append(String.format(Locale.US, " · bot: %.1f%%", bot))
            s.opening?.let { append("\n" + L.t("Opening", "Abertura", "Apertura") + ": ").append(it) }
            val counts = if (state.player == Side.WHITE) s.countsWhite else s.countsBlack
            val line = MoveClass.entries.filter { (counts[it] ?: 0) > 0 }.joinToString("  ") { "${it.symbol} ${counts[it]}" }
            if (line.isNotEmpty()) append('\n').append(line)
        }
        summary.visibility = if (summary.text.isEmpty()) View.GONE else View.VISIBLE
    }

    // ------------------------------------------------------------------ construção da UI

    private fun update(f: (FeatureSettings) -> FeatureSettings) {
        settings = f(settings)
        onSettings(settings)
    }

    private fun section(title: String) {
        column.addView(label(title.uppercase(), 12f, accent, bold = true).apply {
            setPadding(0, dp(14), 0, dp(4))
        })
    }

    private fun tint(sw: Switch) {
        val on = accent
        val off = muted
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = ColorStateList(states, intArrayOf(on, off))
        sw.trackTintList = ColorStateList(states, intArrayOf(ColorMath.scaleAlpha(on, 0.45f), ColorMath.scaleAlpha(off, 0.35f)))
    }

    private fun switch(title: String, get: (FeatureSettings) -> Boolean, set: (FeatureSettings, Boolean) -> FeatureSettings) {
        column.addView(Switch(context).apply {
            text = title
            textSize = 14f
            setTextColor(fg)
            isChecked = get(settings)
            tint(this)
            setPadding(0, dp(4), 0, dp(4))
            setOnCheckedChangeListener { _, v -> update { set(it, v) } }
        })
    }

    private fun styleSwitch(title: String, get: () -> Boolean) {
        column.addView(Switch(context).apply {
            text = title
            textSize = 14f
            setTextColor(fg)
            isChecked = get()
            tint(this)
            setPadding(0, dp(4), 0, dp(4))
            setOnCheckedChangeListener { _, v -> onStyle(style.copy(anim = style.anim.copy(enabled = v))) }
        })
    }

    /**
     * Botão que alterna entre os [values]. Com [styleMode], o valor é o id do tema
     * (a troca vai para [onStyle] em vez de [onSettings]).
     */
    private fun <T> cycler(
        title: String,
        values: List<T>,
        get: (FeatureSettings) -> T,
        show: (T) -> String,
        styleMode: Boolean = false,
        set: (FeatureSettings, T) -> FeatureSettings,
    ) {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(label(title, 14f, fg), LinearLayout.LayoutParams(0, -2, 1f))
        val btn = smallButton(show(get(settings))) {}
        btn.setOnClickListener {
            val cur = values.indexOf(get(settings))
            val next = values[(cur + 1) % values.size]
            if (styleMode) {
                @Suppress("UNCHECKED_CAST")
                onStyle(style.withTheme(next as String))
            } else {
                update { set(it, next) }
                btn.text = show(next)
            }
        }
        row.addView(btn)
        column.addView(row)
    }

    private fun label(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun smallButton(t: String, onClick: () -> Unit) = Button(context).apply {
        text = t
        isAllCaps = false
        textSize = 13f
        setTextColor(ColorMath.readableOn(buttonColor))
        background = GradientDrawable().apply { setColor(buttonColor); cornerRadius = 10 * d }
        setPadding(dp(12), dp(6), dp(12), dp(6))
        minHeight = 0; minimumHeight = 0
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
    }

    private fun dp(v: Int) = (v * d).toInt()
}
