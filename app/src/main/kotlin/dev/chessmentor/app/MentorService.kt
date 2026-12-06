package dev.chessmentor.app

import dev.chessmentor.core.i18n.L
import dev.chessmentor.core.session.FeatureSettings
import dev.chessmentor.core.session.MentorSession
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import dev.chessmentor.app.overlay.DrawerAction
import dev.chessmentor.app.overlay.OverlayController
import dev.chessmentor.core.vision.RgbFrame
import java.nio.ByteOrder

/**
 * Serviço em primeiro plano que captura a tela (MediaProjection), roda o pipeline
 * e mantém o overlay. Iniciado pelo launcher depois que o usuário autoriza a captura.
 */
class MentorService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var store: SettingsStore
    private lateinit var settings: FeatureSettings
    private lateinit var styleStore: StyleStore
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val visionThread = HandlerThread("vision").apply { start() }
    private val vision = Handler(visionThread.looper)
    private var overlay: OverlayController? = null
    private var pipeline: MentorSession? = null
    /** A captura é feita em resolução reduzida (mais rápido e suficiente para ler o tabuleiro). */
    private val captureScale = 0.5f
    private var pixelBuffer = IntArray(0)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (projection != null) return START_NOT_STICKY
        val code = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data: Intent? = intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        if (code != Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        // O Android exige o serviço em primeiro plano ANTES de obter a MediaProjection.
        startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        store = SettingsStore(this)
        settings = store.load()
        styleStore = StyleStore(this)

        val mpm = getSystemService(MediaProjectionManager::class.java)
        val proj = mpm.getMediaProjection(code, data) ?: run { stopSelf(); return START_NOT_STICKY }
        projection = proj
        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { main.post { stopSelf() } }
        }, main)

        val ov = OverlayController(this, settings, styleStore.load(), ::onSettingsChanged, { styleStore.save(it) }, ::onDrawerAction) { open ->
            pipeline?.uiCoveringBoard = open
        }
        overlay = ov
        pipeline = MentorSession(
            engineFactory = { s -> Engines.create(this, s) },
            publish = { state -> main.post { overlay?.render(state, captureScale) } },
            settings = settings,
            log = { Log.i("ChessMentor", it) },
        )
        ov.show()
        styleListener = { st -> main.post { overlay?.applyStyle(st) } }
        languageListener = { main.post { overlay?.applyStyle(styleStore.load()); refreshNotification() } }
        startCapture(proj)
        running = true
        return START_NOT_STICKY
    }

    private fun startCapture(proj: MediaProjection) {
        val (fullW, fullH) = screenSize()
        val w = (fullW * captureScale).toInt()
        val h = (fullH * captureScale).toInt()
        val dpi = resources.displayMetrics.densityDpi
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        virtualDisplay = proj.createVirtualDisplay(
            "chess-mentor", w, h, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface, null, vision,
        )
        vision.post(frameLoop)
    }

    /** Tamanho real da tela, incluindo barras do sistema (é o que a captura enxerga). */
    private fun screenSize(): Pair<Int, Int> {
        val wm = getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }
    }

    private val frameLoop = object : Runnable {
        override fun run() {
            val started = System.currentTimeMillis()
            try {
                grabFrame()?.let { frame ->
                    val ov = overlay ?: return@let
                    pipeline?.onFrame(frame, ov.mask(captureScale))
                }
            } catch (e: Exception) {
                Log.w("ChessMentor", "erro processando quadro", e)
            }
            val period = 1000L / settings.captureFps.coerceIn(1, 10)
            val spent = System.currentTimeMillis() - started
            if (running) vision.postDelayed(this, (period - spent).coerceAtLeast(30))
        }
    }

    /** Converte o último quadro RGBA da ImageReader em ARGB. */
    private fun grabFrame(): RgbFrame? {
        val image = imageReader?.acquireLatestImage() ?: return null
        try {
            val w = image.width
            val h = image.height
            val plane = image.planes[0]
            val ints = plane.buffer.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer()
            val rowInts = plane.rowStride / 4
            if (pixelBuffer.size != w * h) pixelBuffer = IntArray(w * h)
            val px = pixelBuffer
            val row = IntArray(rowInts)
            for (y in 0 until h) {
                ints.position(y * rowInts)
                ints.get(row, 0, minOf(rowInts, ints.remaining()))
                val base = y * w
                for (x in 0 until w) {
                    val v = row[x] // bytes R,G,B,A lidos em little-endian = 0xAABBGGRR
                    px[base + x] = (v and 0xFF00FF00.toInt()) or ((v and 0xFF) shl 16) or ((v shr 16) and 0xFF)
                }
            }
            // Cópia: o pipeline pode guardar referência enquanto o próximo quadro é lido.
            return RgbFrame(w, h, px.copyOf())
        } finally {
            image.close()
        }
    }

    private fun onSettingsChanged(s: FeatureSettings) {
        settings = s
        store.save(s)
        pipeline?.onSettingsChanged(s)
    }

    private fun onDrawerAction(action: DrawerAction) {
        when (action) {
            DrawerAction.COPY_PGN -> {
                val pgn = pipeline?.pgn() ?: return
                getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("PGN", pgn))
                Toast.makeText(this, L.t("PGN copied", "PGN copiado", "PGN copiado"), Toast.LENGTH_SHORT).show()
            }
            DrawerAction.RECALIBRATE -> vision.post { pipeline?.recalibrate() }
            DrawerAction.TOGGLE_PAUSE -> pipeline?.let { it.paused = !it.paused }
            DrawerAction.CLOSE_DRAWER -> overlay?.closeDrawer()
            DrawerAction.STOP -> stopSelf()
        }
    }

    override fun onDestroy() {
        running = false
        styleListener = null
        languageListener = null
        vision.removeCallbacksAndMessages(null)
        pipeline?.shutdown()
        overlay?.hide()
        virtualDisplay?.release()
        imageReader?.close()
        projection?.stop()
        visionThread.quitSafely()
        super.onDestroy()
    }

    private fun refreshNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, L.t("Chess Mentor active", "Chess Mentor ativo", "Chess Mentor activo"), NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 1, Intent(this, MentorService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val open = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(L.t("Chess Mentor active", "Chess Mentor ativo", "Chess Mentor activo"))
            .setContentText(L.t("Analyzing the board on screen", "Analisando o tabuleiro na tela", "Analizando el tablero en pantalla"))
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, L.t("Stop", "Encerrar", "Cerrar"), stop).build())
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_STOP = "dev.chessmentor.STOP"
        const val EXTRA_RESULT_CODE = "code"
        const val EXTRA_RESULT_DATA = "data"
        private const val CHANNEL = "mentor"
        private const val NOTIFICATION_ID = 7

        @Volatile var running = false
            private set

        /** Preenchido enquanto o serviço roda: a tela de estilo usa para aplicar mudanças ao vivo. */
        @Volatile private var styleListener: ((dev.chessmentor.core.style.StyleSettings) -> Unit)? = null

        @Volatile private var languageListener: (() -> Unit)? = null
        /** Avisa o overlay que o idioma mudou (reconstrói a gaveta e a notificação). */
        fun pushLanguage() { languageListener?.invoke() }
        fun pushStyle(s: dev.chessmentor.core.style.StyleSettings) { styleListener?.invoke(s) }

        fun start(context: Context, resultCode: Int, data: Intent) {
            val i = Intent(context, MentorService::class.java)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RESULT_DATA, data)
            context.startForegroundService(i)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, MentorService::class.java).setAction(ACTION_STOP))
        }
    }
}
