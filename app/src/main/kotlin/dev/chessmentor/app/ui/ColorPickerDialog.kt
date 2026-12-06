package dev.chessmentor.app.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.style.ColorMath

/** Seletor de cor: matiz, saturação, brilho, transparência, código hex e paleta rápida. */
object ColorPickerDialog {
    private val QUICK = longArrayOf(
        0xFFFFFFFF, 0xFFD9D9D9, 0xFF808080, 0xFF262522, 0xFF000000,
        0xFFE5484D, 0xFFFF8A3D, 0xFFFFD60A, 0xFF81B64C, 0xFF2FD1A5,
        0xFF3DA9FC, 0xFF6C63FF, 0xFFB267E6, 0xFFFF6FB5, 0xFF00E5FF,
    ).map { it.toInt() }

    fun show(context: Context, title: String, initial: Int, onPick: (Int) -> Unit, onReset: (() -> Unit)? = null) {
        val ui = UiKit(context)
        var color = initial
        var updating = false
        val root = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(4)) }

        val swatch = View(context).apply { layoutParams = LinearLayout.LayoutParams(-1, ui.dp(48)).apply { bottomMargin = ui.dp(8) } }
        val hex = EditText(context).apply {
            setSingleLine(); setText(ColorMath.toHex(initial)); textSize = 15f
            filters = arrayOf(android.text.InputFilter.LengthFilter(9))
        }
        val bars = ArrayList<SeekBar>()
        fun bar(label: String, max: Int, init: Int, onChange: (Int) -> Unit): SeekBar {
            root.addView(TextView(context).apply { text = label; textSize = 12f })
            val sb = SeekBar(context).apply {
                this.max = max; progress = init
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) onChange(p) }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            root.addView(sb)
            bars += sb
            return sb
        }

        val hsv = ColorMath.toHsv(initial)
        var alpha = ColorMath.alpha(initial)
        fun refresh(fromHex: Boolean = false) {
            color = ColorMath.fromHsv(hsv[0], hsv[1], hsv[2], alpha)
            swatch.setBackgroundColor(color)
            if (!fromHex) { updating = true; hex.setText(ColorMath.toHex(color)); updating = false }
        }
        fun syncBars() {
            bars[0].progress = hsv[0].toInt(); bars[1].progress = (hsv[1] * 100).toInt()
            bars[2].progress = (hsv[2] * 100).toInt(); bars[3].progress = alpha
        }

        root.addView(swatch)
        root.addView(hex)
        bar(L.t("Hue", "Matiz", "Matiz"), 360, hsv[0].toInt()) { hsv[0] = it.toFloat(); refresh() }
        bar(L.t("Saturation", "Saturação", "Saturación"), 100, (hsv[1] * 100).toInt()) { hsv[1] = it / 100f; refresh() }
        bar(L.t("Brightness", "Brilho", "Brillo"), 100, (hsv[2] * 100).toInt()) { hsv[2] = it / 100f; refresh() }
        bar(L.t("Opacity (255 = solid)", "Transparência (255 = opaco)", "Transparencia (255 = opaco)"), 255, alpha) { alpha = it; refresh() }

        hex.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (updating) return
                val parsed = ColorMath.parseHex(s.toString()) ?: return
                val h = ColorMath.toHsv(parsed)
                hsv[0] = h[0]; hsv[1] = h[1]; hsv[2] = h[2]; alpha = ColorMath.alpha(parsed)
                refresh(fromHex = true)
                syncBars()
            }
        })

        val palette = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val rows = QUICK.chunked(8)
        val paletteBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(0, ui.dp(8), 0, 0) }
        for (chunk in rows) {
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            for (q in chunk) row.addView(View(context).apply {
                background = ui.rounded(q, 6f, Color.GRAY, 1)
                layoutParams = LinearLayout.LayoutParams(ui.dp(30), ui.dp(30)).apply { setMargins(ui.dp(2), ui.dp(2), ui.dp(2), ui.dp(2)) }
                setOnClickListener {
                    val h = ColorMath.toHsv(q)
                    hsv[0] = h[0]; hsv[1] = h[1]; hsv[2] = h[2]; alpha = 255
                    refresh(); syncBars()
                }
            })
            paletteBox.addView(row)
        }
        palette.addView(paletteBox)
        root.addView(palette)
        refresh()

        AlertDialog.Builder(context)
            .setTitle(title)
            .setView(android.widget.ScrollView(context).apply { addView(root) })
            .setPositiveButton(L.t("Apply", "Aplicar", "Aplicar")) { _, _ -> onPick(color) }
            .setNegativeButton(L.t("Cancel", "Cancelar", "Cancelar"), null)
            .apply { if (onReset != null) setNeutralButton(L.t("Theme default", "Padrão do tema", "Predeterminado del tema")) { _, _ -> onReset() } }
            .show()
    }
}
