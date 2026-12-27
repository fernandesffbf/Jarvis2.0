package com.jarbas.tamagotchi

import android.app.Service
import android.content.Intent
import android.os.IBinder

class OverlayService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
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
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var reactor: SensorReactor
    private lateinit var store: JarbasAtomicStore
    private var overlayView: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var moodText = "JARBAS ON"
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = JarbasAtomicStore(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundSafe()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val lp = WindowManager.LayoutParams(
            260, 260,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 80; y = 320 }
        params = lp

        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var taps = 0
        val view = object : View(this) {
            private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B71C1C") }
            private val visor = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00E5FF") }
            private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFD54F") }
            private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f }

            override fun onDraw(c: Canvas) {
                c.drawRoundRect(30f, 30f, 230f, 210f, 44f, 44f, body)
                c.drawRoundRect(62f, 68f, 198f, 118f, 20f, 20f, visor)
                c.drawCircle(130f, 165f, 20f, gold)
                c.drawText(moodText, 24f, 248f, txt)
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
                    wm.updateViewLayout(view, lp); true
                }
                MotionEvent.ACTION_UP -> {
                    if (kotlin.math.abs(ev.rawX - downX) < 12 && kotlin.math.abs(ev.rawY - downY) < 12) {
                        taps++
                        moodText = when {
                            taps >= 4 -> { taps = 0; "IRRITADO!" }
                            taps == 2 -> "IMPLICOU"
                            else -> "CARINHO"
                        }
                        view.invalidate()
                    }
                    true
                }
                else -> false
            }
        }
        overlayView = view
        wm.addView(view, lp)

        reactor = SensorReactor(this) { evt ->
            moodText = evt
            view.invalidate()
            attentionPulse()
        }.also { it.start() }

        handler.postDelayed(object : Runnable {
            override fun run() {
                val st = store.load()
                if (st.boredom > 75f) {
                    moodText = "TEDIO!"
                    view.invalidate()
                    attentionPulse()
                }
                handler.postDelayed(this, 60_000L)
            }
        }, 60_000L)
    }

    private fun attentionPulse() {
        runCatching {
            val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
            }
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.cameraIdList.firstOrNull()?.let { id ->
                cm.setTorchMode(id, true)
                handler.postDelayed({ runCatching { cm.setTorchMode(id, false) } }, 140L)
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
        overlayView?.let { runCatching { wm.removeView(it) } }
        super.onDestroy()
    }
}
