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
    fun fromTap(tapCount: Int): EmoReaction = when {
        tapCount >= 4 -> EmoReaction(
            state = EmoState.ANGRY,
            bubbleText = "Ei! Chega!",
            speechText = "Ei, chega! Tá abusando.",
            lookX = 0f,
            lookY = 0.1f,
            shakeIntensity = 7f,
            durationMs = 3200L
        )
        tapCount == 2 -> EmoReaction(
            state = EmoState.ANNOYED,
            bubbleText = "Hmm... implicando?",
            speechText = "Hmm, quer implicar comigo?",
            lookX = 0.45f,
            lookY = -0.15f,
            shakeIntensity = 2.5f,
            durationMs = 2400L
        )
        else -> EmoReaction(
            state = EmoState.HAPPY,
            bubbleText = "Opa! ^_^",
            speechText = "Opa, valeu pelo carinho.",
            lookX = 0f,
            lookY = -0.2f,
            shakeIntensity = 1.2f,
            durationMs = 2200L
        )
    }

    fun fromSensor(event: String): EmoReaction = when (event) {
        "FREE_FALL_DROP" -> EmoReaction(
            state = EmoState.SURPRISED,
            bubbleText = "Opa! Queda!",
            speechText = "Segura aí, tô caindo!",
            lookX = 0f,
            lookY = -0.6f,
            shakeIntensity = 11f,
            durationMs = 3500L
        )
        "IMPACT" -> EmoReaction(
            state = EmoState.ANGRY,
            bubbleText = "Ai! Pancada!",
            speechText = "Ai, pegou pesado!",
            lookX = -0.35f,
            lookY = 0.2f,
            shakeIntensity = 9.5f,
            durationMs = 3200L
        )
        else -> EmoReaction(
            state = EmoState.CURIOUS,
            bubbleText = "Terra chamando!",
            speechText = "Ei, tá sacudindo o sistema.",
            lookX = 0.6f,
            lookY = 0f,
            shakeIntensity = 6f,
            durationMs = 2600L
        )
    }

    fun ambientTick(state: JarbasSaveState): EmoReaction {
        if (state.status == LifeStatus.SICK || state.status == LifeStatus.CRITICAL) {
            return EmoReaction(
                state = EmoState.SICK,
                bubbleText = "Bugou... remédio",
                speechText = null,
                lookX = 0f,
                lookY = 0.4f,
                shakeIntensity = 1.5f,
                durationMs = 4500L
            )
        }
        if (state.boredom > 75f) {
            return EmoReaction(
                state = EmoState.BORED,
                bubbleText = "Nada pra fazer...",
                speechText = "Ei, tá meio parado aqui.",
                lookX = -0.7f,
                lookY = 0.2f,
                shakeIntensity = 0f,
                durationMs = 4500L
            )
        }
        return when (Random.nextInt(4)) {
            0 -> EmoReaction(EmoState.CURIOUS, "Olhando o setor", null, -0.75f, -0.2f, 0f, 3000L)
            1 -> EmoReaction(EmoState.CURIOUS, "Tudo calmo", null, 0.75f, -0.1f, 0f, 3000L)
            2 -> EmoReaction(EmoState.SLEEPY, "zZz...", null, 0f, 0.55f, 0f, 4000L)
            else -> EmoReaction(EmoState.IDLE_SCAN, "Na escuta", null, 0f, 0f, 0f, 3200L)
        }
    }
}
