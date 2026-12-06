package dev.chessmentor.app.overlay

import dev.chessmentor.core.session.EngineSource
import dev.chessmentor.core.session.FeatureSettings
import dev.chessmentor.core.session.OverlayState
import dev.chessmentor.core.session.PlayerSide
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import dev.chessmentor.core.chess.Side
import dev.chessmentor.core.hints.HintLevel
import dev.chessmentor.core.review.MoveClass
import java.util.Locale

/** Ações da gaveta que não são opções. */
enum class DrawerAction { COPY_PGN, RECALIBRATE, TOGGLE_PAUSE, CLOSE_DRAWER, STOP }

/**
 * Gaveta de opções aberta pelo botão flutuante. Cada recurso pode ser ligado/desligado;
 * o padrão fica a critério do jogador (salvo entre sessões).
 */
@SuppressLint("UseSwitchCompatOrMaterialCode", "SetTextI18n", "ViewConstructor")
class DrawerView(
    context: Context,
    private var settings: FeatureSettings,
    private val onSettings: (FeatureSettings) -> Unit,
    private val onAction: (DrawerAction) -> Unit,
) : ScrollView(context) {
    private val d = resources.displayMetrics.density
    private val column = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(16))
    }
    private val status = label("", 13f, Color.rgb(200, 200, 200))
    private val summary = label("", 13f, Color.WHITE)
    private val pauseButton: Button

    init {
        background = GradientDrawable().apply {
            setColor(Color.argb(240, 33, 32, 30))
            cornerRadius = 18 * d
        }
        addView(column)

        val header = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(label("♞ Chess Mentor", 18f, Color.WHITE, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(smallButton("✕") { onAction(DrawerAction.CLOSE_DRAWER) })
        column.addView(header)
        column.addView(status)
        column.addView(label("A leitura do tabuleiro pausa enquanto esta gaveta está aberta.", 12f, Color.rgb(150, 150, 150)))
        column.addView(summary)

        section("Análise em tempo real")
        switch("Barra de avaliação", { it.evalBar }) { s, v -> s.copy(evalBar = v) }
        cycler("Nível de dica", HintLevel.entries, { it.hintLevel }, { it.label }) { s, v -> s.copy(hintLevel = v) }
        cycler("Setas de melhores lances", listOf(1, 2, 3), { it.arrows }, { "$it" }) { s, v -> s.copy(arrows = v) }
        switch("Alertas de ameaça (peças penduradas)", { it.threatAlerts }) { s, v -> s.copy(threatAlerts = v) }
        switch("Mensagens do treinador", { it.coachMessages }) { s, v -> s.copy(coachMessages = v) }

        section("Classificação de lances")
        switch("Classificar meus lances", { it.classifyMoves }) { s, v -> s.copy(classifyMoves = v) }
        switch("Classificar lances do bot também", { it.classifyOpponent }) { s, v -> s.copy(classifyOpponent = v) }

        section("Engine")
        cycler("Fonte", EngineSource.entries, { it.engineSource }, { it.label }) { s, v -> s.copy(engineSource = v) }
        cycler("Tempo por lance", listOf(500, 1000, 2000, 4000), { it.thinkTimeMs }, { String.format(Locale.US, "%.1f s", it / 1000.0) }) { s, v -> s.copy(thinkTimeMs = v) }
        cycler("Threads", listOf(1, 2, 4), { it.threads }, { "$it" }) { s, v -> s.copy(threads = v) }
        cycler("Meu lado", PlayerSide.entries, { it.playerSide }, { it.label }) { s, v -> s.copy(playerSide = v) }
        cycler("Capturas por segundo", listOf(2, 3, 5), { it.captureFps }, { "$it" }) { s, v -> s.copy(captureFps = v) }

        section("Em breve")
        for (name in listOf(
            "Explicações dos lances em linguagem natural",
            "Importar histórico do Chess.com",
            "Perfil de fraquezas",
            "Quebra-cabeças com os seus erros",
            "Diário de aberturas",
            "Análise do uso do relógio",
            "Bots com estilo humano (Maia)",
        )) {
            column.addView(Switch(context).apply {
                text = name; isEnabled = false; setTextColor(Color.GRAY); textSize = 14f
                setPadding(0, dp(4), 0, dp(4))
            })
        }

        section("Ações")
        val actions = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(smallButton("Copiar PGN") { onAction(DrawerAction.COPY_PGN) })
        actions.addView(smallButton("Recalibrar") { onAction(DrawerAction.RECALIBRATE) })
        pauseButton = smallButton("Pausar") { onAction(DrawerAction.TOGGLE_PAUSE) }
        actions.addView(pauseButton)
        column.addView(actions)
        column.addView(smallButton("Encerrar Chess Mentor") { onAction(DrawerAction.STOP) })
    }

    fun render(state: OverlayState) {
        status.text = state.status ?: if (state.board == null) "Procurando o tabuleiro…" else "Acompanhando a partida (${state.moveCount} lances)"
        pauseButton.text = if (state.paused) "Retomar" else "Pausar"
        val s = state.summary
        summary.text = if (s == null || (s.countsWhite.isEmpty() && s.countsBlack.isEmpty())) "" else buildString {
            val mine = if (state.player == Side.WHITE) s.accuracyWhite else s.accuracyBlack
            val bot = if (state.player == Side.WHITE) s.accuracyBlack else s.accuracyWhite
            append(String.format(Locale.US, "Precisão — você: %.1f%%", mine))
            if (bot > 0) append(String.format(Locale.US, " · bot: %.1f%%", bot))
            s.opening?.let { append("\nAbertura: ").append(it) }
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
        column.addView(label(title.uppercase(), 12f, Color.rgb(129, 182, 76), bold = true).apply {
            setPadding(0, dp(14), 0, dp(4))
        })
    }

    private fun switch(title: String, get: (FeatureSettings) -> Boolean, set: (FeatureSettings, Boolean) -> FeatureSettings) {
        column.addView(Switch(context).apply {
            text = title
            textSize = 14f
            setTextColor(Color.WHITE)
            isChecked = get(settings)
            setPadding(0, dp(4), 0, dp(4))
            setOnCheckedChangeListener { _, v -> update { set(it, v) } }
        })
    }

    private fun <T> cycler(
        title: String,
        values: List<T>,
        get: (FeatureSettings) -> T,
        show: (T) -> String,
        set: (FeatureSettings, T) -> FeatureSettings,
    ) {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(label(title, 14f, Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f))
        val btn = smallButton(show(get(settings))) {}
        btn.setOnClickListener {
            val cur = values.indexOf(get(settings))
            val next = values[(cur + 1) % values.size]
            update { set(it, next) }
            btn.text = show(next)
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
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply { setColor(Color.rgb(69, 67, 64)); cornerRadius = 10 * d }
        setPadding(dp(12), dp(6), dp(12), dp(6))
        minHeight = 0; minimumHeight = 0
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
    }

    private fun dp(v: Int) = (v * d).toInt()
}
