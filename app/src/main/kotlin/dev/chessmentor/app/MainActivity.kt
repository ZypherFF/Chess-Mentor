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
            serviceStatus.text = "Captura de tela não autorizada."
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
                "Análise em tempo real com Stockfish por cima do app do Chess.com.\n" +
                    "Uso pessoal, somente em partidas contra bots.",
                15f, Color.rgb(200, 200, 200),
            ),
        )

        col.addView(text("1. Sobreposição", 17f, bold = true))
        overlayStatus = text("", 14f, Color.rgb(200, 200, 200))
        col.addView(overlayStatus)
        col.addView(button("Permitir sobreposição a outros apps") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })

        col.addView(text("2. Engine", 17f, bold = true))
        engineStatus = text("", 14f, Color.rgb(200, 200, 200))
        col.addView(engineStatus)

        col.addView(text("3. Estilo e animações", 17f, bold = true))
        styleStatus = text("", 14f, Color.rgb(200, 200, 200))
        col.addView(styleStatus)
        col.addView(button("Personalizar temas, cores e animações") { startActivity(Intent(this, StyleActivity::class.java)) })

        col.addView(text("4. Jogar", 17f, bold = true))
        col.addView(
            text(
                "Ao iniciar, o Android pergunta o que compartilhar: escolha a TELA INTEIRA. " +
                    "Depois abra uma partida contra bot — o Mentor calibra na posição inicial.",
                14f, Color.rgb(200, 200, 200),
            ),
        )
        col.addView(button("Iniciar e abrir o Chess.com", primary = true) { start() })
        stopButton = button("Encerrar o Mentor") { MentorService.stop(this); refresh() }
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
        overlayStatus.text = if (Settings.canDrawOverlays(this)) "✓ Permitida" else "✗ Ainda não permitida"
        val local = Engines.stockfishBinary(this).exists()
        engineStatus.text = if (local) "✓ Stockfish embutido no app" else
            "Stockfish local não encontrado neste APK — será usada a API remota (precisa de internet)."
        val st = StyleStore(this).load()
        styleStatus.text = "Tema atual: ${st.baseTheme.emoji} ${st.baseTheme.name}" +
            (if (st.customized) " (com ajustes)" else "") + if (st.anim.enabled) " · animações ligadas" else " · animações desligadas"
        serviceStatus.text = if (MentorService.running) "Mentor ativo." else ""
    }

    private fun start() {
        if (!Settings.canDrawOverlays(this)) {
            serviceStatus.text = "Permita a sobreposição primeiro (passo 1)."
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
