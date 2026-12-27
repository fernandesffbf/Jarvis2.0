
package com.jarbas.tamagotchi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

    private var state: JarbasSaveState = JarbasSaveState()
    private var tick = 0f
    private var speechText = "Pronto, senhor."
    private var angryLevel = 0

    // CARREGA A IMAGEM DO JARBAS AUTOMATICAMENTE
    // Procura jarbas_chibi.png na pasta drawable
    private val spriteBitmap: Bitmap? by lazy {
        try {
            val resId = resources.getIdentifier(
                "jarbas_chibi",
                "drawable",
                context.packageName
            )

            if (resId != 0) {
                BitmapFactory.decodeResource(resources, resId)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    // CONFIGURAÇÃO DA IMAGEM
    private val spritePaint = Paint(
        Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
    )

    // CENÁRIO
    private val wallPaint = Paint().apply {
        color = Color.parseColor("#111827")
    }

    private val floorPaint = Paint().apply {
        color = Color.parseColor("#1F2937")
    }

    // ARMADURA
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#090D16")
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeJoin = Paint.Join.ROUND
    }

    private val redArmor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C81E1E")
    }

    private val goldArmor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F59E0B")
    }

    private val darkMetal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
    }

    // LUZ DOS OLHOS E REATOR
    private val glowEye = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        setShadowLayer(
            12f,
            0f,
            0f,
            Color.parseColor("#38BDF8")
        )
    }

    // BALÃO DE FALA
    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E5E7EB")
        textSize = 28f
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    // ATUALIZA O ESTADO DO JARBAS
    fun updateState(
        newState: JarbasSaveState,
        speech: String? = null,
        angry: Int = angryLevel
    ) {
        state = newState

        if (!speech.isNullOrBlank()) {
            speechText = speech
        }

        angryLevel = angry.coerceIn(0, 3)

        invalidate()
    }

    // ANIMAÇÃO DO PERSONAGEM
    fun stepAnimation() {
        tick += 0.22f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        if (w <= 0f || h <= 0f) return

        val floorY = h * 0.80f

        // FUNDO
        canvas.drawRect(
            0f,
            0f,
            w,
            floorY,
            wallPaint
        )

        // CHÃO
        canvas.drawRect(
            0f,
            floorY,
            w,
            h,
            floorPaint
        )

        // BALÃO DE FALA
        canvas.drawRoundRect(
            20f,
            18f,
            w - 20f,
            64f,
            16f,
            16f,
            bubblePaint
        )

        canvas.drawText(
            speechText.take(46),
            34f,
            50f,
            textPaint
        )

        // MOVIMENTO SUAVE
        val bob = if (state.status == LifeStatus.DEAD) {
            0f
        } else {
            (sin(tick.toDouble()) * 6.0).toFloat()
        }

        val cx = w * 0.5f

        // CARREGA E DESENHA A IMAGEM REAL
        val bmp = spriteBitmap

        if (bmp != null && state.status != LifeStatus.DEAD) {

            val maxH = (floorY - 76f).coerceAtLeast(80f)

            // DIMENSIONAMENTO AUTOMÁTICO
            val scale = minOf(
                maxH / bmp.height.toFloat(),
                (w * 0.65f) / bmp.width.toFloat()
            )

            val dw = bmp.width * scale
            val dh = bmp.height * scale

            // CENTRALIZA O JARBAS
            val dst = RectF(
                cx - dw / 2f,
                floorY - dh + bob,
                cx + dw / 2f,
                floorY + bob
            )

            canvas.drawBitmap(
                bmp,
                null,
                dst,
                spritePaint
            )

            return
        }

        // PERSONAGEM ALTERNATIVO
        // USADO CASO NÃO ENCONTRE A IMAGEM

        val baseY = floorY + bob

        // CABEÇA
        canvas.drawOval(
            cx - 72f,
            baseY - 142f,
            cx + 72f,
            baseY - 26f,
            redArmor
        )

        canvas.drawOval(
            cx - 72f,
            baseY - 142f,
            cx + 72f,
            baseY - 26f,
            outline
        )

        // CAPACETE DOURADO
        val faceplate = Path().apply {
            moveTo(cx - 46f, baseY - 122f)
            lineTo(cx, baseY - 96f)
            lineTo(cx + 46f, baseY - 122f)
            lineTo(cx + 34f, baseY - 58f)
            lineTo(cx, baseY - 46f)
            lineTo(cx - 34f, baseY - 58f)
            close()
        }

        canvas.drawPath(faceplate, goldArmor)
        canvas.drawPath(faceplate, outline)

        // OLHOS
        glowEye.color = if (angryLevel >= 2) {
            Color.parseColor("#FB7185")
        } else {
            Color.parseColor("#38BDF8")
        }

        canvas.drawRoundRect(
            cx - 38f,
            baseY - 86f,
            cx - 8f,
            baseY - 72f,
            6f,
            6f,
            glowEye
        )

        canvas.drawRoundRect(
            cx + 8f,
            baseY - 86f,
            cx + 38f,
            baseY - 72f,
            6f,
            6f,
            glowEye
        )

        // TRONCO
        canvas.drawRoundRect(
            cx - 44f,
            baseY - 44f,
            cx + 44f,
            baseY - 4f,
            18f,
            18f,
            redArmor
        )

        canvas.drawRoundRect(
            cx - 44f,
            baseY - 44f,
            cx + 44f,
            baseY - 4f,
            18f,
            18f,
            outline
        )

        // REATOR ARC
        canvas.drawCircle(
            cx,
            baseY - 24f,
            10f,
            glowEye
        )

        // BRAÇO ESQUERDO
        canvas.drawRoundRect(
            cx - 64f,
            baseY - 24f,
            cx - 22f,
            baseY + 4f,
            10f,
            10f,
            darkMetal
        )

        // BRAÇO DIREITO
        canvas.drawRoundRect(
            cx + 22f,
            baseY - 24f,
            cx + 64f,
            baseY + 4f,
            10f,
            10f,
            goldArmor
        )
    }
}
