package com.jarbas.tamagotchi

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin

class JarbasStageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    enum class RoomZone { CENTER, FRIDGE, BATH, MEDS, DESK_TOYS }

    private var state: JarbasSaveState = JarbasSaveState()
    private var tick = 0f
    private var speechText: String = "Pronto, senhor."
    private var angryLevel: Int = 0
    private var activeZone: RoomZone = RoomZone.CENTER
    private var currentXRatio: Float = 0.5f

    private var magicTimer = 0f
    private var screamTimer = 0f
    private var poopTimer = 0f
    private var crackedScreen = false

    private val wallPaint = Paint().apply { color = Color.parseColor("#111827") }
    private val floorPaint = Paint().apply { color = Color.parseColor("#1F2937") }
    private val propDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#334155") }
    private val propLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1") }
    private val screenGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0EA5E9") }
    private val medCross = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }
    private val toyGold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
    private val highlightStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8"); style = Paint.Style.STROKE; strokeWidth = 3.5f
    }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#090D16"); style = Paint.Style.STROKE; strokeWidth = 6f; strokeJoin = Paint.Join.ROUND
    }
    private val redArmor = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C81E1E") }
    private val goldArmor = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
    private val glowEye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") }
    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B") }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E5E7EB"); textSize = 26f }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8"); textSize = 18f }
    private val magicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8"); style = Paint.Style.STROKE; strokeWidth = 5f }
    private val screamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FACC15"); style = Paint.Style.STROKE; strokeWidth = 6f }
    private val poopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#78350F") }
    private val crackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 3f }

    fun updateState(newState: JarbasSaveState, speech: String? = null, angry: Int = angryLevel) {
        state = newState
        if (!speech.isNullOrBlank()) speechText = speech
        angryLevel = angry.coerceIn(0, 3)
        crackedScreen = state.status == LifeStatus.DEAD || state.health < 20f
        invalidate()
    }

    fun focusZone(zone: RoomZone) { activeZone = zone; invalidate() }
    fun triggerMagic() { magicTimer = 1f; speechText = "Pulso arcano!"; invalidate() }
    fun triggerScream() { screamTimer = 1f; speechText = "TÔ COM FOME! AAAA!"; invalidate() }
    fun triggerPoopThrow() { poopTimer = 1f; speechText = "Toma isso! (raiva)"; invalidate() }

    fun stepAnimation() {
        tick += 0.25f
        magicTimer = (magicTimer - 0.04f).coerceAtLeast(0f)
        screamTimer = (screamTimer - 0.045f).coerceAtLeast(0f)
        poopTimer = (poopTimer - 0.035f).coerceAtLeast(0f)

        val targetRatio = when (activeZone) {
            RoomZone.FRIDGE -> 0.14f
            RoomZone.BATH -> 0.34f
            RoomZone.MEDS -> 0.66f
            RoomZone.DESK_TOYS -> 0.86f
            RoomZone.CENTER -> if (state.boredom > 65f) (0.5f + sin(tick * 0.22) * 0.32).toFloat() else 0.5f
        }
        currentXRatio += (targetRatio - currentXRatio) * 0.14f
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

        canvas.drawRoundRect(16f, 12f, w - 16f, 56f, 14f, 14f, bubblePaint)
        canvas.drawText(speechText.take(52), 28f, 42f, textPaint)

        drawRoomProps(canvas, w, floorY)

        val bob = if (state.status == LifeStatus.DEAD) 0f else (sin(tick.toDouble()) * 5.0).toFloat()
        val cx = (w * currentXRatio).coerceIn(w * 0.12f, w * 0.88f)
        val baseY = floorY + bob
        val step = if (state.status == LifeStatus.DEAD) 0f else (sin(tick * 1.6) * 8.0).toFloat()

        canvas.drawOval(cx - 46f, floorY - 8f, cx + 46f, floorY + 12f, propDark)
        canvas.drawRoundRect(cx - 34f, baseY - 56f, cx - 10f, baseY - 8f, 10f, 10f, redArmor)
        canvas.drawRoundRect(cx + 10f, baseY - 56f, cx + 34f, baseY - 8f, 10f, 10f, goldArmor)
        canvas.drawRoundRect(cx - 42f, baseY - 96f, cx + 42f, baseY - 46f, 18f, 18f, redArmor)
        canvas.drawRoundRect(cx - 42f, baseY - 96f, cx + 42f, baseY - 46f, 18f, 18f, outline)

        canvas.drawRoundRect(cx - 60f, baseY - 90f + step, cx - 38f, baseY - 56f + step, 10f, 10f, goldArmor)
        canvas.drawRoundRect(cx + 38f, baseY - 90f - step, cx + 60f, baseY - 56f - step, 10f, 10f, goldArmor)

        canvas.drawOval(cx - 56f, baseY - 172f, cx + 56f, baseY - 82f, redArmor)
        canvas.drawOval(cx - 56f, baseY - 172f, cx + 56f, baseY - 82f, outline)

        val faceplate = Path().apply {
            moveTo(cx - 36f, baseY - 154f); lineTo(cx, baseY - 134f); lineTo(cx + 36f, baseY - 154f)
            lineTo(cx + 26f, baseY - 104f); lineTo(cx, baseY - 94f); lineTo(cx - 26f, baseY - 104f)
            close()
        }
        canvas.drawPath(faceplate, goldArmor)
        canvas.drawPath(faceplate, outline)

        glowEye.color = when {
            state.status == LifeStatus.DEAD -> Color.parseColor("#64748B")
            angryLevel >= 2 -> Color.parseColor("#FB7185")
            else -> Color.parseColor("#38BDF8")
        }
        canvas.drawRoundRect(cx - 30f, baseY - 132f, cx - 6f, baseY - 118f, 5f, 5f, glowEye)
        canvas.drawRoundRect(cx + 6f, baseY - 132f, cx + 30f, baseY - 118f, 5f, 5f, glowEye)

        if (magicTimer > 0f) canvas.drawCircle(cx, baseY - 95f, (1f - magicTimer) * 140f + 30f, magicPaint)
        if (screamTimer > 0f) canvas.drawCircle(cx, baseY - 125f, (1f - screamTimer) * 160f + 24f, screamPaint)
        if (poopTimer > 0f) {
            val t = 1f - poopTimer
            val px = cx + t * (w * 0.35f)
            val py = (baseY - 90f) - sin(t * Math.PI).toFloat() * 70f + t * 40f
            canvas.drawCircle(px, py, 16f, poopPaint)
        }
        if (crackedScreen) {
            canvas.drawLine(0f, 0f, w * 0.45f, h * 0.45f, crackPaint)
            canvas.drawLine(w, h * 0.15f, w * 0.35f, h * 0.85f, crackPaint)
        }
    }

    private fun drawRoomProps(canvas: Canvas, w: Float, floorY: Float) {
        val fridge = RectF(w * 0.04f, floorY - 112f, w * 0.21f, floorY)
        canvas.drawRoundRect(fridge, 8f, 8f, propLight)
        canvas.drawText("GELAD.", fridge.left + 8f, floorY + 20f, labelPaint)
        if (activeZone == RoomZone.FRIDGE) canvas.drawRoundRect(fridge, 8f, 8f, highlightStroke)

        val bath = RectF(w * 0.26f, floorY - 68f, w * 0.42f, floorY)
        canvas.drawRoundRect(bath, 6f, 6f, propDark)
        canvas.drawText("BANHO", bath.left + 10f, floorY + 20f, labelPaint)
        if (activeZone == RoomZone.BATH) canvas.drawRoundRect(bath, 6f, 6f, highlightStroke)

        val meds = RectF(w * 0.58f, floorY - 46f, w * 0.72f, floorY)
        canvas.drawRoundRect(meds, 6f, 6f, propLight)
        canvas.drawRect(meds.centerX() - 4f, meds.top + 10f, meds.centerX() + 4f, meds.bottom - 10f, medCross)
        canvas.drawRect(meds.left + 10f, meds.centerY() - 4f, meds.right - 10f, meds.centerY() + 4f, medCross)
        canvas.drawText("REMÉDIO", meds.left + 6f, floorY + 20f, labelPaint)
        if (activeZone == RoomZone.MEDS) canvas.drawRoundRect(meds, 6f, 6f, highlightStroke)

        val desk = RectF(w * 0.77f, floorY - 56f, w * 0.96f, floorY)
        canvas.drawRoundRect(desk, 5f, 5f, propDark)
        canvas.drawRoundRect(desk.left + 12f, desk.top - 52f, desk.right - 12f, desk.top - 6f, 6f, 6f, screenGlow)
        canvas.drawCircle(desk.left + 6f, floorY - 10f, 8f, toyGold)
        canvas.drawText("PC/JOGOS", desk.left + 8f, floorY + 20f, labelPaint)
        if (activeZone == RoomZone.DESK_TOYS) canvas.drawRoundRect(desk, 5f, 5f, highlightStroke)
    }
}
