package com.jarbas.tamagotchi

import kotlin.random.Random

enum class EmoState {
    IDLE_SCAN,
    HAPPY,
    CURIOUS,
    ANNOYED,
    ANGRY,
    SURPRISED,
    SLEEPY,
    BORED,
    SICK
}

data class EmoReaction(
    val state: EmoState,
    val bubbleText: String,
    val speechText: String?,
    val lookX: Float,       // -1f (esq) .. +1f (dir)
    val lookY: Float,       // -1f (cima) .. +1f (baixo)
    val shakeIntensity: Float,
    val durationMs: Long
)

object EmoReactionEngine {
    private val herminiaTouchLines = listOf(
        "Ei, me solta que eu não sou saco de pancada!",
        "Tira a mão, garoto, tô trabalhando!",
        "Ai, minha coluna! Respeita a armadura!",
        "Passou do ponto, hein? Vai caçar o que fazer!"
    )

    private val herminiaAnnoyedLines = listOf(
        "Hmm, tá testando minha paciência hoje?",
        "Já falei que não é pra ficar cutucando!",
        "Olha a educação, senhor!"
    )

    private val herminiaHappyLines = listOf(
        "Assim sim, agora você me respeita.",
        "Opa, deu uma moralzinha, hein?",
        "Até que enfim um carinho decente."
    )

    private val herminiaShakeLines = listOf(
        "Ei! Vai derrubar a casa inteira!",
        "Para de chacoalhar que eu não sou liquidificador!",
        "Segura firme, meu filho, tá achando que é montanha-russa?"
    )

    fun fromTap(tapCount: Int): EmoReaction = when {
        tapCount >= 4 -> {
            val fala = herminiaTouchLines.random()
            EmoReaction(
                state = EmoState.ANGRY,
                bubbleText = "Me solta, garoto!",
                speechText = fala,
                lookX = 0f,
                lookY = 0.1f,
                shakeIntensity = 7f,
                durationMs = 3400L
            )
        }
        tapCount == 2 -> {
            val fala = herminiaAnnoyedLines.random()
            EmoReaction(
                state = EmoState.ANNOYED,
                bubbleText = "Tira a mão!",
                speechText = fala,
                lookX = 0.45f,
                lookY = -0.15f,
                shakeIntensity = 2.5f,
                durationMs = 2600L
            )
        }
        else -> {
            val fala = herminiaHappyLines.random()
            EmoReaction(
                state = EmoState.HAPPY,
                bubbleText = "Aí sim! ^_^",
                speechText = fala,
                lookX = 0f,
                lookY = -0.2f,
                shakeIntensity = 1.2f,
                durationMs = 2400L
            )
        }
    }

    fun fromSensor(event: String): EmoReaction = when (event) {
        "FREE_FALL_DROP" -> EmoReaction(
            state = EmoState.SURPRISED,
            bubbleText = "Jesus, tô caindo!",
            speechText = "Jesus, segura que eu tô caindo!",
            lookX = 0f,
            lookY = -0.6f,
            shakeIntensity = 11f,
            durationMs = 3500L
        )
        "IMPACT" -> EmoReaction(
            state = EmoState.ANGRY,
            bubbleText = "Ai, que pancada!",
            speechText = "Ai! Vai quebrar o negócio todo!",
            lookX = -0.35f,
            lookY = 0.2f,
            shakeIntensity = 9.5f,
            durationMs = 3200L
        )
        else -> {
            val fala = herminiaShakeLines.random()
            EmoReaction(
                state = EmoState.CURIOUS,
                bubbleText = "Não sou liquidificador!",
                speechText = fala,
                lookX = 0.6f,
                lookY = 0f,
                shakeIntensity = 6f,
                durationMs = 2800L
            )
        }
    }

    fun ambientTick(state: JarbasSaveState): EmoReaction {
        if (state.status == LifeStatus.SICK || state.status == LifeStatus.CRITICAL) {
            return EmoReaction(
                state = EmoState.SICK,
                bubbleText = "Cadê meu remédio?",
                speechText = "Tô passando mal, ninguém liga pra mim.",
                lookX = 0f,
                lookY = 0.4f,
                shakeIntensity = 1.5f,
                durationMs = 4500L
            )
        }
        if (state.boredom > 75f) {
            return EmoReaction(
                state = EmoState.BORED,
                bubbleText = "Tédio de novela...",
                speechText = "Ninguém fala comigo aqui, que abandono.",
                lookX = -0.7f,
                lookY = 0.2f,
                shakeIntensity = 0f,
                durationMs = 4500L
            )
        }
        return when (Random.nextInt(4)) {
            0 -> EmoReaction(EmoState.CURIOUS, "De olho em tudo", null, -0.75f, -0.2f, 0f, 3000L)
            1 -> EmoReaction(EmoState.CURIOUS, "Fiscalizando", null, 0.75f, -0.1f, 0f, 3000L)
            2 -> EmoReaction(EmoState.SLEEPY, "zZz... nem me chame", null, 0f, 0.55f, 0f, 4000L)
            else -> EmoReaction(EmoState.IDLE_SCAN, "Na escuta", null, 0f, 0f, 0f, 3200L)
        }
    }
}
