package dev.chessmentor.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.i18n.Lang

/**
 * O "launcher": confere permissões, pede autorização de captura de tela,
 * liga o serviço do overlay e abre o app do Chess.com.
 */
@SuppressLint("SetTextI18n")
class MainActivity : ComponentActivity() {
    private lateinit var overlayStatus: TextView
    private lateinit var engineStatus: TextView
    private lateinit var styleStatus: TextView
    private lateinit var serviceStatus: TextView
    private lateinit var stopButton: Button

    private val capture = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val data = r.data
        if (r.resultCode == RESULT_OK && data != null) {
            MentorService.start(this, r.resultCode, data)
            launchChessCom()
        } else {
            serviceStatus.text = L.t("Screen capture was not authorized.", "Captura de tela não autorizada.", "La captura de pantalla no fue autorizada.")
        }
    }

    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(40), dp(24), dp(24))
            setBackgroundColor(Color.rgb(38, 37, 34))
        }
        fun text(t: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(this).apply {
            text = t; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(6), 0, dp(6))
        }
        fun button(t: String, primary: Boolean = false, onClick: () -> Unit) = Button(this).apply {
            text = t; isAllCaps = false; textSize = 16f; setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(if (primary) Color.rgb(129, 182, 76) else Color.rgb(69, 67, 64)); cornerRadius = 14 * d
            }
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(-1, dp(54)).apply { setMargins(0, dp(8), 0, dp(4)) }
        }

        col.addView(text("♞ Chess Mentor", 28f, bold = true))
        col.addView(
            text(
                L.t("Real-time Stockfish analysis on top of the Chess.com app.", "Análise em tempo real com Stockfish por cima do app do Chess.com.", "Análisis en tiempo real con Stockfish sobre la app de Chess.com.") + "\n" +
                    L.t("Personal use, bot games only.", "Uso pessoal, somente em partidas contra bots.", "Uso personal, solo en partidas contra bots."),
                15f, Color.rgb(200, 200, 200),
            ),
        )

        col.addView(text("🌐 "+ L.t("Language", "Idioma", "Idioma"), 17f, bold = true))
        val langRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (lang in Lang.entries) {
            val selected = lang == L.lang
            langRow.addView(Button(this).apply {
                text = "${lang.flag}\n${lang.nativeName}"; isAllCaps = false; textSize = 12f; setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(if (selected) Color.rgb(129, 182, 76) else Color.rgb(69, 67, 64)); cornerRadius = 14 * d
                }
                setOnClickListener {
                    if (lang != L.lang) {
                        LanguageStore(this@MainActivity).save(lang)
                        MentorService.pushLanguage()
                        recreate()
                    }
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(64), 1f).apply { setMargins(dp(3), dp(8), dp(3), dp(4)) }
            })
        }
        col.addView(langRow)

        col.addView(text("1. "+L.t("Overlay", "Sobreposição", "Superposición"), 17f, bold = true))
        overlayStatus = text("", 14f, Color.rgb(200, 200, 200))
        col.addView(overlayStatus)
        col.addView(button(L.t("Allow overlay over other apps", "Permitir sobreposição a outros apps", "Permitir superposición sobre otras apps")) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })

        col.addView(text("2. "+L.t("Engine", "Engine", "Motor"), 17f, bold = true))
        engineStatus = text("", 14f, Color.rgb(200, 200, 200))
        col.addView(engineStatus)

        col.addView(text("3. "+L.t("Style and animations", "Estilo e animações", "Estilo y animaciones"), 17f, bold = true))
        styleStatus = text("", 14f, Color.rgb(200, 200, 200))
        col.addView(styleStatus)
        col.addView(button(L.t("Customize themes, colors and animations", "Personalizar temas, cores e animações", "Personalizar temas, colores y animaciones")) { startActivity(Intent(this, StyleActivity::class.java)) })

        col.addView(text("4. "+L.t("Play", "Jogar", "Jugar"), 17f, bold = true))
        col.addView(
            text(
                L.t("When you start, Android asks what to share: choose ENTIRE SCREEN. ", "Ao iniciar, o Android pergunta o que compartilhar: escolha a TELA INTEIRA. ", "Al iniciar, Android pregunta qué compartir: elige PANTALLA COMPLETA. ") +
                    L.t("Then open a game against a bot — Mentor calibrates on the starting position.", "Depois abra uma partida contra bot — o Mentor calibra na posição inicial.", "Luego abre una partida contra un bot: Mentor se calibra en la posición inicial."),
                14f, Color.rgb(200, 200, 200),
            ),
        )
        col.addView(button(L.t("Start and open Chess.com", "Iniciar e abrir o Chess.com", "Iniciar y abrir Chess.com"), primary = true) { start() })
        stopButton = button(L.t("Stop Mentor", "Encerrar o Mentor", "Cerrar Mentor")) { MentorService.stop(this); refresh() }
        col.addView(stopButton)
        serviceStatus = text("", 14f, Color.rgb(200, 200, 200)).apply { gravity = Gravity.CENTER_HORIZONTAL }
        col.addView(serviceStatus)

        setContentView(ScrollView(this).apply { addView(col); setBackgroundColor(Color.rgb(38, 37, 34)) })

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        overlayStatus.text = if (Settings.canDrawOverlays(this)) L.t("✓ Allowed", "✓ Permitida", "✓ Permitida") else L.t("✗ Not allowed yet", "✗ Ainda não permitida", "✗ Aún no permitida")
        val local = Engines.stockfishBinary(this).exists()
        engineStatus.text = if (local) L.t("✓ Stockfish bundled in the app", "✓ Stockfish embutido no app", "✓ Stockfish incluido en la app") else
            L.t("Local Stockfish not found in this APK — the remote API will be used (needs internet).", "Stockfish local não encontrado neste APK — será usada a API remota (precisa de internet).", "Stockfish local no encontrado en este APK: se usará la API remota (necesita internet).")
        val st = StyleStore(this).load()
        styleStatus.text = "${L.t("Current theme", "Tema atual", "Tema actual")}: ${st.baseTheme.emoji} ${st.baseTheme.name}" +
            (if (st.customized) " ("+L.t("customized", "com ajustes", "personalizado")+")" else "") +
            if (st.anim.enabled) " · "+L.t("animations on", "animações ligadas", "animaciones activadas") else " · "+L.t("animations off", "animações desligadas", "animaciones desactivadas")
        serviceStatus.text = if (MentorService.running) L.t("Mentor is running.", "Mentor ativo.", "Mentor activo.") else ""
    }

    private fun start() {
        if (!Settings.canDrawOverlays(this)) {
            serviceStatus.text = L.t("Allow the overlay first (step 1).", "Permita a sobreposição primeiro (passo 1).", "Permite primero la superposición (paso 1).")
            return
        }
        if (MentorService.running) { launchChessCom(); return }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val intent = if (Build.VERSION.SDK_INT >= 34) {
            // Força a captura da tela inteira (as coordenadas do overlay batem com a captura).
            mpm.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else mpm.createScreenCaptureIntent()
        capture.launch(intent)
    }

    private fun launchChessCom() {
        val launch = packageManager.getLaunchIntentForPackage(CHESS_PACKAGE)
        if (launch != null) startActivity(launch)
        else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$CHESS_PACKAGE")))
    }

    companion object {
        const val CHESS_PACKAGE = "com.chess"
    }
}
