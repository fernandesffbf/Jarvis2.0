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

    private val wallPaint = Paint().apply { color = Color.parseColor("#111827") }
    private val floorPaint = Paint().apply { color = Color.parseColor("#1F2937") }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#24324A")
        strokeWidth = 2f
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B91C1C") }
    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBBF24") }
    private val visorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22D3EE") }
    private val dirtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#854D0E") }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E5E7EB")
        textSize = 30f
    }

    fun updateState(newState: JarbasSaveState) {
        state = newState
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

        val floorY = h * 0.76f
        canvas.drawRect(0f, 0f, w, floorY, wallPaint)
        canvas.drawRect(0f, floorY, w, h, floorPaint)

        // Grade discreta de laboratório
        var x = 0f
        while (x < w) {
            canvas.drawLine(x, 0f, x, floorY, gridPaint)
            x += 80f
        }

        // Sujeira acumulada no chão
        repeat(state.cleanPassesRequired.coerceAtMost(6)) { i ->
            val dx = (w * (0.15f + i * 0.13f))
            canvas.drawOval(dx - 24f, floorY + 8f, dx + 24f, floorY + 34f, dirtPaint)
        }

        val cx = w * 0.5f
        val bob = if (state.status == LifeStatus.DEAD) 0f else (sin(tick.toDouble()) * 10.0).toFloat()
        val baseY = floorY - 12f + bob

        if (state.status == LifeStatus.DEAD) {
            canvas.drawRoundRect(cx - 55f, baseY - 120f, cx + 55f, baseY, 24f, 24f, floorPaint)
            canvas.drawText("RIP", cx - 24f, baseY - 58f, textPaint)
        } else {
            // Corpo mini-mecha original
            canvas.drawRoundRect(cx - 58f, baseY - 135f, cx + 58f, baseY - 22f, 34f, 34f, bodyPaint)
            canvas.drawRoundRect(cx - 38f, baseY - 115f, cx + 38f, baseY - 76f, 16f, 16f, visorPaint)
            canvas.drawCircle(cx, baseY - 46f, 14f, goldPaint)
            // Pernas
            canvas.drawRect(cx - 36f, baseY - 24f, cx - 12f, baseY, goldPaint)
            canvas.drawRect(cx + 12f, baseY - 24f, cx + 36f, baseY, goldPaint)
        }

        val statusLabel = when (state.status) {
            LifeStatus.HEALTHY -> "ONLINE"
            LifeStatus.SICK -> "DOENTE"
            LifeStatus.CRITICAL -> "CRITICO"
            LifeStatus.DEAD -> "OFFLINE / MORTO"
        }
        canvas.drawText("LAB J.A.R.B.A.S. • $statusLabel", 24f, 44f, textPaint)
    }
}
