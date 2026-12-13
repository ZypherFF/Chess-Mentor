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
 * Foreground service that captures the screen (MediaProjection), runs the pipeline
 * and keeps the overlay. Started by the launcher once capture is authorized.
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
    /** Capture uses a reduced resolution: faster, and enough to read the board. */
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

        // Android requires the foreground service BEFORE obtaining the MediaProjection.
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

    /** Real screen size, including system bars (what the capture sees). */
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
                Log.w("ChessMentor", "error processing frame", e)
            }
            val period = 1000L / settings.captureFps.coerceIn(1, 10)
            val spent = System.currentTimeMillis() - started
            if (running) vision.postDelayed(this, (period - spent).coerceAtLeast(30))
        }
    }

    /** Converts the latest ImageReader RGBA frame to ARGB. */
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
                    val v = row[x] // R,G,B,A bytes read as little-endian = 0xAABBGGRR
                    px[base + x] = (v and 0xFF00FF00.toInt()) or ((v and 0xFF) shl 16) or ((v shr 16) and 0xFF)
                }
            }
            // Copy: the pipeline may keep a reference while the next frame is read.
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

        /** Set while the service runs, so the style screen can apply changes live. */
        @Volatile private var styleListener: ((dev.chessmentor.core.style.StyleSettings) -> Unit)? = null

        @Volatile private var languageListener: (() -> Unit)? = null
        /** Tells the overlay the language changed (rebuilds the drawer and notification). */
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
