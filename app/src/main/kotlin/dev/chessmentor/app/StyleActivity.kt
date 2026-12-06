package dev.chessmentor.app

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import dev.chessmentor.app.ui.ColorPickerDialog
import dev.chessmentor.app.ui.StylePreviewView
import dev.chessmentor.app.ui.UiKit
import dev.chessmentor.core.render.DemoScene
import dev.chessmentor.core.style.AnimationConfig
import dev.chessmentor.core.style.ArrowEntrance
import dev.chessmentor.core.style.ArrowStyle
import dev.chessmentor.core.style.BadgePalette
import dev.chessmentor.core.style.ColorMath
import dev.chessmentor.core.style.ColorSlot
import dev.chessmentor.core.style.StyleSettings
import dev.chessmentor.core.style.ThemePresets
import java.util.Locale

/**
 * Estilo e animações: temas prontos, cores personalizadas e animações, com prévia ao vivo
 * (a mesma que desenha o overlay na partida). Salva a cada mudança e, com o Mentor ligado,
 * aplica na hora.
 */
@SuppressLint("SetTextI18n", "UseSwitchCompatOrMaterialCode")
class StyleActivity : ComponentActivity() {
    private enum class Tab(val label: String) { THEMES("Temas"), COLORS("Cores"), ANIM("Animações") }

    private lateinit var ui: UiKit
    private lateinit var store: StyleStore
    private lateinit var preview: StylePreviewView
    private var style = StyleSettings()
    private var tab = Tab.THEMES
    private var scene: DemoScene? = null
    private var scrollY = 0
    private var content: ScrollView? = null

    private val bg get() = ColorMath.withAlpha(style.color(ColorSlot.DRAWER_BG), 255)
    private val fg get() = style.color(ColorSlot.DRAWER_TEXT)
    private val muted get() = style.color(ColorSlot.DRAWER_MUTED)
    private val accent get() = style.color(ColorSlot.DRAWER_ACCENT)
    private val surface get() = ColorMath.mix(bg, fg, 0.12f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = UiKit(this)
        store = StyleStore(this)
        style = store.load()
        preview = StylePreviewView(this)
        preview.setStyle(style)
        build()
    }

    /** Salva, aplica ao vivo e (se preciso) reconstrói a tela com as cores novas. */
    private fun commit(s: StyleSettings, rebuild: Boolean = true) {
        style = s
        store.save(s)
        MentorService.pushStyle(s)
        preview.setStyle(s)
        if (rebuild) build()
    }

    private fun build() {
        scrollY = content?.scrollY ?: 0
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(ui.dp(16), ui.dp(36), ui.dp(16), 0)
        }

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(ui.text("Estilo e animações", 20f, fg, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(ui.button("Concluir", surface, fg) { finish() })
        root.addView(header)

        // Prévia fixa no topo (a lista de opções rola por baixo dela).
        (preview.parent as? LinearLayout)?.removeView(preview)
        val previewWidth = (resources.displayMetrics.widthPixels * 0.58f).toInt()
        root.addView(preview, LinearLayout.LayoutParams(previewWidth, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })

        val scenes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        scenes.addView(chip("Auto", scene == null) { scene = null; preview.scene = null; build() })
        for (sc in DemoScene.entries) scenes.addView(chip(sc.label, scene == sc) { scene = sc; preview.scene = sc; build() })
        scenes.addView(chip("▶ Repetir", false) { preview.replay() })
        root.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(scenes) })

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, ui.dp(6), 0, ui.dp(2)) }
        for (t in Tab.entries) tabs.addView(chip(t.label, tab == t) { tab = t; scrollY = 0; build() }, LinearLayout.LayoutParams(0, -2, 1f).apply {
            setMargins(ui.dp(3), 0, ui.dp(3), 0)
        })
        root.addView(tabs)

        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, ui.dp(4), 0, ui.dp(32)) }
        when (tab) {
            Tab.THEMES -> themesTab(column)
            Tab.COLORS -> colorsTab(column)
            Tab.ANIM -> animTab(column)
        }
        val sv = ScrollView(this).apply { addView(column); isVerticalScrollBarEnabled = false }
        content = sv
        root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        sv.post { sv.scrollTo(0, scrollY) }
    }

    // ----------------------------------------------------------------------- Temas

    private fun themesTab(col: LinearLayout) {
        col.addView(heading("Temas prontos"))
        for (pair in ThemePresets.ALL.chunked(2)) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (t in pair) row.addView(themeCard(t.id), LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
            if (pair.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            col.addView(row)
        }
        if (style.customized) col.addView(note("O tema tem ajustes seus (cores/setas/selos). Escolher outro tema os descarta."))

        col.addView(heading("Setas"))
        val arrows = flow()
        arrows.addView(chip("Seguir o tema", style.arrowStyle == null) { commit(style.copy(arrowStyle = null)) })
        for (a in ArrowStyle.entries) arrows.addView(chip(a.label, style.arrowStyle == a) { commit(style.copy(arrowStyle = a)) })
        col.addView(scroll(arrows))

        col.addView(heading("Selos dos lances (Brilhante … Capivarada)"))
        val badges = flow()
        badges.addView(chip("Seguir o tema", style.badgePalette == null) { commit(style.copy(badgePalette = null)) })
        for (b in BadgePalette.entries) badges.addView(chip(b.label, style.badgePalette == b) { commit(style.copy(badgePalette = b)) })
        col.addView(scroll(badges))

        col.addView(heading("Ajustes finos"))
        slider(col, "Espessura das setas", style.arrowThickness, 0.7f, 1.3f, { "${(it * 100).toInt()}%" }) { commit(style.copy(arrowThickness = it), false) }
        slider(col, "Opacidade do overlay", style.overlayOpacity, 0.4f, 1f, { "${(it * 100).toInt()}%" }) { commit(style.copy(overlayOpacity = it), false) }
        slider(col, "Tamanho dos textos", style.textScale, 0.8f, 1.4f, { "${(it * 100).toInt()}%" }) { commit(style.copy(textScale = it), false) }

        col.addView(heading("Compartilhar"))
        col.addView(note("O código leva tema, cores e animações. Mande para outro aparelho ou guarde como backup."))
        val share = flow()
        share.addView(ui.button("Copiar código", surface, fg) {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("estilo", style.encode()))
            toast("Código copiado")
        })
        share.addView(ui.button("Colar código", surface, fg) {
            val text = getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
            val decoded = StyleSettings.decode(text)
            if (decoded == null) toast("A área de transferência não tem um código de estilo válido") else { commit(decoded); toast("Estilo aplicado") }
        })
        share.addView(ui.button("Restaurar padrão", surface, fg) { commit(StyleSettings()) })
        col.addView(scroll(share))
    }

    private fun themeCard(id: String): View {
        val t = ThemePresets.byId(id)
        val selected = style.themeId == id
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10))
            background = ui.rounded(ColorMath.withAlpha(t.color(ColorSlot.DRAWER_BG), 255), 14f, if (selected) accent else surface, if (selected) 3 else 1)
            isClickable = true
            setOnClickListener { commit(style.withTheme(id)) }
        }
        card.addView(ui.text("${t.emoji} ${t.name}", 15f, t.color(ColorSlot.DRAWER_TEXT), bold = true))
        val dots = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, ui.dp(8), 0, 0) }
        for (slot in listOf(ColorSlot.ARROW_BEST, ColorSlot.ARROW_SECOND, ColorSlot.DANGER, ColorSlot.OPPORTUNITY, ColorSlot.DRAWER_ACCENT)) {
            dots.addView(View(this).apply {
                background = ui.rounded(ColorMath.withAlpha(t.color(slot), 255), 20f)
                layoutParams = LinearLayout.LayoutParams(ui.dp(18), ui.dp(18)).apply { rightMargin = ui.dp(5) }
            })
        }
        card.addView(dots)
        return card
    }

    // ----------------------------------------------------------------------- Cores

    private fun colorsTab(col: LinearLayout) {
        col.addView(note("Toque numa cor para mudar. Cada ajuste vale sobre o tema atual (${style.baseTheme.emoji} ${style.baseTheme.name})."))
        for ((group, slots) in ColorSlot.entries.groupBy { it.group }) {
            col.addView(heading(group))
            for (slot in slots) col.addView(colorRow(slot))
        }
        col.addView(ui.button("Limpar minhas cores", surface, fg) { commit(style.copy(overrides = emptyMap())) })
    }

    private fun colorRow(slot: ColorSlot): View {
        val color = style.color(slot)
        val custom = slot in style.overrides
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            background = ui.rounded(surface, 10f)
            isClickable = true
            setOnClickListener {
                ColorPickerDialog.show(
                    this@StyleActivity, "${slot.group} · ${slot.label}", color,
                    onPick = { commit(style.withColor(slot, it)) },
                    onReset = if (custom) ({ commit(style.resetColor(slot)) }) else null,
                )
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, ui.dp(3), 0, ui.dp(3)) }
        }
        // O quadradinho mostra a cor sobre um fundo xadrez simples para a transparência aparecer.
        row.addView(View(this).apply {
            background = ui.rounded(color, 8f, muted, 1)
            layoutParams = LinearLayout.LayoutParams(ui.dp(34), ui.dp(34)).apply { rightMargin = ui.dp(12) }
        })
        row.addView(ui.text(slot.label, 14f, fg), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(ui.text(if (custom) "● ${ColorMath.toHex(color).substring(2)}" else ColorMath.toHex(color).substring(2), 12f, if (custom) accent else muted))
        return row
    }

    // ----------------------------------------------------------------------- Animações

    private fun animTab(col: LinearLayout) {
        val a = style.anim
        fun set(f: (AnimationConfig) -> AnimationConfig, rebuild: Boolean = true) = commit(style.copy(anim = f(style.anim)), rebuild)

        col.addView(toggle("Animações ligadas", a.enabled) { v -> set({ it.copy(enabled = v) }) })
        col.addView(ui.button("▶ Reproduzir de novo", accent, ui.readable(accent)) { preview.replay() })
        slider(col, "Velocidade", a.speed, 0.5f, 2f, { String.format(Locale.US, "%.1f×", it) }) { v -> set({ it.copy(speed = v) }, false) }
        slider(col, "Intensidade", a.intensity, 0.3f, 1.6f, { String.format(Locale.US, "%.1f×", it) }) { v -> set({ it.copy(intensity = v) }, false) }

        col.addView(heading("Entrada das setas"))
        val ent = flow()
        for (e in ArrowEntrance.entries) ent.addView(chip(e.label, a.arrowEntrance == e) { set({ c -> c.copy(arrowEntrance = e) }) })
        col.addView(scroll(ent))

        col.addView(heading("Efeitos"))
        col.addView(toggle("Seta do melhor lance pulsando", a.arrowPulse) { v -> set({ it.copy(arrowPulse = v) }) })
        col.addView(toggle("Zoom na peça pendurada", a.dangerZoom) { v -> set({ it.copy(dangerZoom = v) }) })
        col.addView(toggle("Pulso na peça do bot capturável", a.opportunityPulse) { v -> set({ it.copy(opportunityPulse = v) }) })
        col.addView(toggle("Selo do lance salta ao aparecer", a.badgePop) { v -> set({ it.copy(badgePop = v) }) })
        col.addView(toggle("Selo treme nos erros", a.badgeShake) { v -> set({ it.copy(badgeShake = v) }) })
        col.addView(toggle("Estrelinhas nos lances brilhantes", a.sparkles) { v -> set({ it.copy(sparkles = v) }) })
        col.addView(toggle("Barra de avaliação desliza suave", a.evalTween) { v -> set({ it.copy(evalTween = v) }) })
        col.addView(toggle("Mensagem entra deslizando", a.messageSlide) { v -> set({ it.copy(messageSlide = v) }) })
        col.addView(toggle("Mensagem digitada letra a letra", a.typewriter) { v -> set({ it.copy(typewriter = v) }) })
        col.addView(toggle("Botão ♞ respirando", a.bubbleBreath) { v -> set({ it.copy(bubbleBreath = v) }) })
        col.addView(toggle("Gaveta desliza ao abrir", a.drawerSlide) { v -> set({ it.copy(drawerSlide = v) }) })
        col.addView(note("Animações redesenham a tela ~30 vezes por segundo só enquanto algo se mexe. Em aparelhos mais fracos, desligue o pulso e a respiração."))
    }

    // ----------------------------------------------------------------------- componentes

    private fun heading(t: String) = ui.text(t.uppercase(), 12f, accent, bold = true).apply { setPadding(0, ui.dp(16), 0, ui.dp(4)) }
    private fun note(t: String) = ui.text(t, 12f, muted).apply { setPadding(0, ui.dp(2), 0, ui.dp(4)) }
    private fun flow() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    private fun scroll(row: LinearLayout) = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }

    private fun chip(t: String, selected: Boolean, onClick: () -> Unit) = ui.chip(t, selected, accent, surface, fg, onClick)

    private fun toggle(title: String, on: Boolean, onChange: (Boolean) -> Unit) = Switch(this).apply {
        text = title; textSize = 14f; setTextColor(fg); isChecked = on
        setPadding(0, ui.dp(6), 0, ui.dp(6))
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(states, intArrayOf(accent, muted))
        trackTintList = ColorStateList(states, intArrayOf(ColorMath.scaleAlpha(accent, 0.45f), ColorMath.scaleAlpha(muted, 0.35f)))
        setOnCheckedChangeListener { _, v -> onChange(v) }
    }

    private fun slider(col: LinearLayout, title: String, value: Float, min: Float, max: Float, show: (Float) -> String, onChange: (Float) -> Unit) {
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, ui.dp(8), 0, 0) }
        val shown = ui.text(show(value), 13f, muted)
        head.addView(ui.text(title, 14f, fg), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(shown)
        col.addView(head)
        col.addView(SeekBar(this).apply {
            this.max = 100
            progress = ((value - min) / (max - min) * 100).toInt()
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val v = min + (max - min) * p / 100f
                    shown.text = show(v)
                    onChange(v)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
}
