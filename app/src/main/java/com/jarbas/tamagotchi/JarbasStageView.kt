package com.jarbas.tamagotchi

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin

class JarbasStageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var state: JarbasSaveState = JarbasSaveState()
    private var tick = 0f
    private var speechText: String = "Pronto, senhor."
    private var angryLevel: Int = 0

    private val wallPaint = Paint().apply { color = Color.parseColor("#111827") }
    private val floorPaint = Paint().apply { color = Color.parseColor("#1F2937") }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#24324A")
        strokeWidth = 2f
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B91C1C") }
    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBBF24") }
    private val visorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22D3EE")
        strokeWidth = 6f
        style = Paint.Style.FILL
    }
    private val browPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F8FAFC")
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
    }
    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B") }
    private val dirtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#854D0E") }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E5E7EB")
        textSize = 28f
    }

    fun updateState(newState: JarbasSaveState, speech: String? = null, angry: Int = angryLevel) {
        state = newState
        if (!speech.isNullOrBlank()) speechText = speech
        angryLevel = angry.coerceIn(0, 3)
        invalidate()
    }

    fun stepAnimation() {
        tick += 0.22f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val floorY = h * 0.78f
        canvas.drawRect(0f, 0f, w, floorY, wallPaint)
        canvas.drawRect(0f, floorY, w, h, floorPaint)

        var x = 0f
        while (x < w) {
            canvas.drawLine(x, 0f, x, floorY, gridPaint)
            x += 80f
        }

        // Balão de fala no topo
        canvas.drawRoundRect(20f, 56f, w - 20f, 102f, 18f, 18f, bubblePaint)
        canvas.drawText(speechText.take(46), 34f, 88f, textPaint)

        repeat(state.cleanPassesRequired.coerceAtMost(6)) { i ->
            val dx = w * (0.15f + i * 0.13f)
            canvas.drawOval(dx - 24f, floorY + 8f, dx + 24f, floorY + 34f, dirtPaint)
        }

        val cx = w * 0.5f
        val bob = if (state.status == LifeStatus.DEAD) 0f else (sin(tick.toDouble()) * 8.0).toFloat()
        val baseY = floorY - 10f + bob

        if (state.status == LifeStatus.DEAD) {
            canvas.drawRoundRect(cx - 55f, baseY - 120f, cx + 55f, baseY, 24f, 24f, floorPaint)
            canvas.drawText("RIP", cx - 24f, baseY - 58f, textPaint)
        } else {
            // Antena
            canvas.drawLine(cx, baseY - 154f, cx, baseY - 132f, browPaint)
            canvas.drawCircle(cx, baseY - 158f, 7f, eyePaint)

            // Corpo e capacete
            canvas.drawRoundRect(cx - 58f, baseY - 135f, cx + 58f, baseY - 22f, 34f, 34f, bodyPaint)
            canvas.drawRoundRect(cx - 42f, baseY - 118f, cx + 42f, baseY - 72f, 18f, 18f, visorPaint)

            val blinking = (tick % 18f) > 17.2f
            val isSick = state.status == LifeStatus.SICK || state.status == LifeStatus.CRITICAL
            eyePaint.color = when {
                angryLevel >= 2 -> Color.parseColor("#FB7185")
                isSick -> Color.parseColor("#A3E635")
                else -> Color.parseColor("#22D3EE")
            }

            if (isSick) {
                drawCrossEye(canvas, cx - 20f, baseY - 95f, eyePaint)
                drawCrossEye(canvas, cx + 20f, baseY - 95f, eyePaint)
            } else if (blinking) {
                canvas.drawLine(cx - 31f, baseY - 95f, cx - 10f, baseY - 95f, browPaint)
                canvas.drawLine(cx + 10f, baseY - 95f, cx + 31f, baseY - 95f, browPaint)
            } else {
                canvas.drawCircle(cx - 20f, baseY - 95f, 10f, eyePaint)
                canvas.drawCircle(cx + 20f, baseY - 95f, 10f, eyePaint)
                val pupil = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawCircle(cx - 17f, baseY - 98f, 3.5f, pupil)
                canvas.drawCircle(cx + 23f, baseY - 98f, 3.5f, pupil)
            }

            // Sobrancelhas expressivas
            if (angryLevel >= 2) {
                canvas.drawLine(cx - 34f, baseY - 114f, cx - 8f, baseY - 104f, browPaint)
                canvas.drawLine(cx + 34f, baseY - 114f, cx + 8f, baseY - 104f, browPaint)
            } else if (state.boredom > 65f) {
                canvas.drawLine(cx - 32f, baseY - 108f, cx - 10f, baseY - 114f, browPaint)
                canvas.drawLine(cx + 32f, baseY - 108f, cx + 10f, baseY - 114f, browPaint)
            }

            // Reator / boca animada
            val pulse = 11f + ((sin(tick * 2.0) + 1.0) * 3.0).toFloat()
            canvas.drawCircle(cx, baseY - 46f, pulse, goldPaint)
            canvas.drawRect(cx - 36f, baseY - 24f, cx - 12f, baseY, goldPaint)
            canvas.drawRect(cx + 12f, baseY - 24f, cx + 36f, baseY, goldPaint)
        }

        val statusLabel = when (state.status) {
            LifeStatus.HEALTHY -> "ONLINE"
            LifeStatus.SICK -> "DOENTE"
            LifeStatus.CRITICAL -> "CRITICO"
            LifeStatus.DEAD -> "OFFLINE / MORTO"
        }
        canvas.drawText("LAB J.A.R.B.A.S. • $statusLabel", 20f, 38f, textPaint)
    }

    private fun drawCrossEye(canvas: Canvas, x: Float, y: Float, paint: Paint) {
        val p = Paint(paint).apply { strokeWidth = 5f }
        canvas.drawLine(x - 8f, y - 8f, x + 8f, y + 8f, p)
        canvas.drawLine(x + 8f, y - 8f, x - 8f, y + 8f, p)
    }
}
