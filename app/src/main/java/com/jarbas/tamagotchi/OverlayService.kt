package com.jarbas.tamagotchi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var reactor: SensorReactor
    private lateinit var store: JarbasAtomicStore
    private lateinit var logs: JarbasLogStore
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var overlayView: View? = null

    private var currentReaction = EmoReaction(
        state = EmoState.IDLE_SCAN,
        bubbleText = "Na escuta",
        speechText = null,
        lookX = 0f,
        lookY = 0f,
        shakeIntensity = 0f,
        durationMs = 0L
    )
    private var reactionUntilMs = 0L
    private var animTick = 0f
    private var lastFlashMs = 0L
    private var baseX = 60
    private var shakeOffsetX = 0
    private var lpRef: WindowManager.LayoutParams? = null
    private val handler = Handler(Looper.getMainLooper())

    private val spriteBitmap: Bitmap? by lazy {
        val resId = resources.getIdentifier("jarbas_chibi", "drawable", packageName)
        if (resId != 0) BitmapFactory.decodeResource(resources, resId) else null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = JarbasAtomicStore(this)
        logs = JarbasLogStore(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundSafe()

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("pt", "BR")
                tts?.setPitch(0.96f)
                tts?.setSpeechRate(1.04f)
                ttsReady = true
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val lp = WindowManager.LayoutParams(
            350, 450,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = baseX
            y = 300
        }
        lpRef = lp

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var taps = 0

        val view = object : View(this) {
            private val bubble = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CC0F172A") }
            private val armor = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B71C1C") }
            private val trim = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFD54F") }
            private val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B") }
            private val visor = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
            private val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00E5FF") }
            private val brow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                strokeWidth = 6f
                strokeCap = Paint.Cap.ROUND
            }
            private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f }

            override fun onDraw(c: Canvas) {
                val bob = (sin(animTick.toDouble()) * 5.0).toFloat()
                val step = (sin(animTick * 1.6) * 10.0).toFloat()
                val cx = width * 0.5f

                // Balão de fala
                c.drawRoundRect(14f, 8f, width - 14f, 54f, 16f, 16f, bubble)
                c.drawText(currentReaction.bubbleText.take(24), 26f, 38f, txt)

                val bmp = spriteBitmap
                if (bmp != null) {
                    val maxH = (height - 74f).coerceAtLeast(120f)
                    val scale = (maxH / bmp.height.toFloat()).coerceAtMost((width * 0.88f) / bmp.width.toFloat())
                    val dw = bmp.width * scale
                    val dh = bmp.height * scale
                    val dst = RectF(cx - dw / 2f, height - dh + bob, cx + dw / 2f, height + bob)
                    c.drawBitmap(bmp, null, dst, null)
                } else {
                    // Fallback mecha chibi com corpo completo
                    c.drawLine(cx, 66f + bob, cx, 88f + bob, brow)
                    c.drawCircle(cx, 64f + bob, 7f, eye)

                    c.drawRoundRect(cx - 56f, 86f + bob, cx + 56f, 186f + bob, 32f, 32f, armor)
                    c.drawRoundRect(cx - 42f, 104f + bob, cx + 42f, 160f + bob, 18f, 18f, visor)

                    c.drawRect(cx - 18f, 184f + bob, cx + 18f, 202f + bob, dark)
                    val armSwing = if (currentReaction.state == EmoState.ANGRY) -step else step * 0.5f
                    c.drawRoundRect(cx - 98f, 208f + bob + armSwing, cx - 60f, 304f + bob + armSwing, 18f, 18f, armor)
                    c.drawCircle(cx - 79f, 306f + bob + armSwing, 14f, trim)
                    c.drawRoundRect(cx + 60f, 208f + bob - armSwing, cx + 98f, 304f + bob - armSwing, 18f, 18f, armor)
                    c.drawCircle(cx + 79f, 306f + bob - armSwing, 14f, trim)

                    c.drawRoundRect(cx - 64f, 198f + bob, cx + 64f, 326f + bob, 26f, 26f, armor)
                    c.drawCircle(cx, 254f + bob, 18f, trim)
                    c.drawCircle(cx, 254f + bob, 9f, eye)

                    c.drawRect(cx - 52f, 322f + bob, cx + 52f, 342f + bob, dark)
                    c.drawRoundRect(cx - 54f, 340f + bob, cx - 12f, 412f + bob + step * 0.4f, 14f, 14f, armor)
                    c.drawRoundRect(cx - 60f, 402f + bob + step * 0.4f, cx - 8f, 434f + bob + step * 0.4f, 12f, 12f, trim)
                    c.drawRoundRect(cx + 12f, 340f + bob, cx + 54f, 412f + bob - step * 0.4f, 14f, 14f, armor)
                    c.drawRoundRect(cx + 8f, 402f + bob - step * 0.4f, cx + 60f, 434f + bob - step * 0.4f, 12f, 12f, trim)
                }

                // Camada de olhos e sobrancelhas estilo EMO
                val lookDx = currentReaction.lookX * 14f
                val lookDy = currentReaction.lookY * 10f
                val blink = (animTick % 16f) > 15.2f

                eye.color = when (currentReaction.state) {
                    EmoState.ANGRY, EmoState.ANNOYED -> Color.parseColor("#FB7185")
                    EmoState.SICK -> Color.parseColor("#A3E635")
                    EmoState.HAPPY -> Color.parseColor("#34D399")
                    else -> Color.parseColor("#00E5FF")
                }

                val eyeY = 132f + bob + lookDy
                if (blink || currentReaction.state == EmoState.SLEEPY) {
                    c.drawLine(cx - 34f + lookDx, eyeY, cx - 10f + look
