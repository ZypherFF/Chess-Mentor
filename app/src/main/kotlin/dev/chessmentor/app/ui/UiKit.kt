package dev.chessmentor.app.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Pequenas peças de interface montadas por código (o app não usa XML de layout). */
class UiKit(val context: Context) {
    val d = context.resources.displayMetrics.density
    fun dp(v: Int) = (v * d).toInt()

    fun text(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    fun rounded(fill: Int, radiusDp: Float = 12f, strokeColor: Int = 0, strokeDp: Int = 0) = GradientDrawable().apply {
        setColor(fill); cornerRadius = radiusDp * d
        if (strokeDp > 0) setStroke(dp(strokeDp), strokeColor)
    }

    fun button(t: String, fill: Int, textColor: Int, size: Float = 14f, onClick: () -> Unit) = Button(context).apply {
        text = t; isAllCaps = false; textSize = size; setTextColor(textColor)
        background = rounded(fill, 10f)
        setPadding(dp(12), dp(6), dp(12), dp(6))
        minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
    }

    /** Botão de escolha (chip) com estado marcado/desmarcado. */
    fun chip(t: String, selected: Boolean, accent: Int, surface: Int, text: Int, onClick: () -> Unit) = TextView(context).apply {
        this.text = t; textSize = 13f; gravity = Gravity.CENTER
        setTextColor(if (selected) readable(accent) else text)
        background = rounded(if (selected) accent else surface, 18f)
        setPadding(dp(12), dp(7), dp(12), dp(7))
        isClickable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
    }

    fun readable(bg: Int): Int = dev.chessmentor.core.style.ColorMath.readableOn(bg)

    fun spacer(hDp: Int) = View(context).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(hDp)) }
}
