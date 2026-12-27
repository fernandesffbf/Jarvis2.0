package com.jarbas.tamagotchi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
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
    private var moodText = "Opa, senhor!"
    private var anger = 0
    private var animTick = 0f
    private var lastFlashMs = 0L
    private val handler = Handler(Looper.getMainLooper())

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
            320, 320,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 80
            y = 360
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var taps = 0

        val view = object : View(this) {
            private val bubble = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CC0F172A") }
            private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B71C1C") }
            private val visor = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
            private val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00E5FF") }
            private val brow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                strokeWidth = 6f
                strokeCap = Paint.Cap.ROUND
            }
            private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFD54F") }
            private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f }

            override fun onDraw(c: Canvas) {
                val bob = (sin(animTick.toDouble()) * 6.0).toFloat()
                c.drawRoundRect(12f, 8f, 308f, 54f, 16f, 16f, bubble)
                c.drawText(moodText.take(22), 24f, 38f, txt)

                c.drawRoundRect(74f, 74f + bob, 246f, 246f + bob, 44f, 44f, body)
                c.drawRoundRect(102f, 102f + bob, 218f, 162f + bob, 20f, 20f, visor)

                val blink = (animTick % 16f) > 15.2f
                eye.color = if (anger >= 2) Color.parseColor("#FB7185") else Color.parseColor("#00E5FF")

                if (blink) {
                    c.drawLine(116f, 132f + bob, 146f, 132f + bob, brow)
                    c.drawLine(174f, 132f + bob, 204f, 132f + bob, brow)
                } else {
                    c.drawCircle(131f, 132f + bob, 12f, eye)
                    c.drawCircle(189f, 132f + bob, 12f, eye)
                }

                if (anger >= 2) {
                    c.drawLine(114f, 108f + bob, 150f, 120f + bob, brow)
                    c.drawLine(206f, 108f + bob, 170f, 120f + bob, brow)
                }

                c.drawCircle(160f, 202f + bob, 20f, gold)
            }
        }

        view.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY; startX = lp.x; startY = lp.y; true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = startX + (ev.rawX - downX).toInt()
                    lp.y = startY + (ev.rawY - downY).toInt()
                    wm.updateViewLayout(view, lp)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(ev.rawX - downX) < 14 && abs(ev.rawY - downY) < 14) {
                        taps++
                        when {
                            taps >= 4 -> {
                                taps = 0
                                anger = 3
                                moodText = "Ei, para com isso!"
                                speak("Ei, para com isso! Tô ficando irritado.")
                            }
                            taps == 2 -> {
                                anger = 1
                                moodText = "Quer implicar?"
                                speak("Quer implicar logo comigo?")
                            }
                            else -> {
                                anger = 0
                                moodText = "Valeu pelo carinho"
                                speak("Valeu pelo carinho, senhor.")
                            }
                        }
                        view.invalidate()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            overlayView = view
            wm.addView(view, lp)
        }.onFailure { logs.append("OVERLAY_ADD", it) }

        reactor = SensorReactor(this) { evt ->
            anger = 2
            moodText = when (evt) {
                "FREE_FALL_DROP" -> "Segura a queda!"
                "IMPACT" -> "Ai! Bateu feio!"
                else -> "Ei, tá sacudindo!"
            }
            speak(moodText)
            view.invalidate()

            val now = System.currentTimeMillis()
            val allowFlash = (evt == "FREE_FALL_DROP" || evt == "IMPACT") && (now - lastFlashMs > 45_000L)
            if (allowFlash) {
                lastFlashMs = now
                attentionPulse(useFlash = true)
            } else if (evt == "SHAKE") {
                attentionPulse(useFlash = false)
            }
        }.also { it.start() }

        handler.post(object : Runnable {
            override fun run() {
                animTick += 0.3f
                view.invalidate()
                handler.postDelayed(this, 140L)
            }
        })

        handler.postDelayed(object : Runnable {
            override fun run() {
                val st = store.load()
                if (st.boredom > 75f) {
                    moodText = "Tédio total!"
                    speak("Ei, tô no tédio aqui.")
                    view.invalidate()
                    attentionPulse(useFlash = false)
                }
                handler.postDelayed(this, 60_000L)
            }
        }, 60_000L)
    }

    private fun speak(text: String) {
        if (ttsReady) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarbas_ov")
        }
    }

    private fun attentionPulse(useFlash: Boolean = false) {
        runCatching {
            @Suppress("DEPRECATION")
            val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(140, VibrationEffect.DEFAULT_AMPLITUDE))
            }
            if (useFlash) {
                val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
                cm.cameraIdList.firstOrNull()?.let { id ->
                    cm.setTorchMode(id, true)
                    handler.postDelayed({ runCatching { cm.setTorchMode(id, false) } }, 120L)
                }
            }
        }
    }

    private fun startForegroundSafe() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel("jarbas_fg", "J.A.R.B.A.S.", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
            val n = Notification.Builder(this, "jarbas_fg")
                .setContentTitle("J.A.R.B.A.S. ativo")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .build()
            startForeground(1, n)
        }
    }

    override fun onDestroy() {
        reactor.stop()
        handler.removeCallbacksAndMessages(null)
        tts?.shutdown()
        overlayView?.let { runCatching { wm.removeView(it) } }
        super.onDestroy()
    }
}
