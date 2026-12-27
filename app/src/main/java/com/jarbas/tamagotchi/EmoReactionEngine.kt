package com.jarbas.tamagotchi

import kotlin.random.Random

enum class EmoState {
    IDLE_SCAN, HAPPY, CURIOUS, ANNOYED, ANGRY, SURPRISED, SLEEPY, BORED, SICK, CRACKED, DANCING
}

data class EmoReaction(
    val state: EmoState,
    val bubbleText: String,
    val speechText: String?,
    val lookX: Float,
    val lookY: Float,
    val shakeIntensity: Float,
    val durationMs: Long
)

object EmoReactionEngine {
    private val touchAngry = listOf(
        "Ei, me solta que eu não sou saco de pancada!",
        "Tira a mão, garoto, tô trabalhando!",
        "Ai, minha coluna! Respeita a armadura!"
    )
    private val touchAnnoyed = listOf(
        "Hmm, tá testando minha paciência hoje?",
        "Já falei que não é pra ficar cutucando!"
    )
    private val touchHappy = listOf(
        "Assim sim, agora você me respeita.",
        "Opa, deu uma moralzinha, hein?"
    )
    private val shakeLines = listOf(
        "Ei! Vai derrubar a casa inteira!",
        "Para de chacoalhar que eu não sou liquidificador!"
    )

    fun fromTap(tapCount: Int): EmoReaction = when {
        tapCount >= 4 -> EmoReaction(EmoState.ANGRY, "Me solta, garoto!", touchAngry.random(), 0f, 0.1f, 7f, 3400L)
        tapCount == 2 -> EmoReaction(EmoState.ANNOYED, "Tira a mão!", touchAnnoyed.random(), 0.45f, -0.15f, 2.5f, 2600L)
        else -> EmoReaction(EmoState.HAPPY, "Aí sim! ^_^", touchHappy.random(), 0f, -0.2f, 1.2f, 2400L)
    }

    fun fromSensor(event: String): EmoReaction = when (event) {
        "FREE_FALL_DROP" -> EmoReaction(EmoState.CRACKED, "Eita, falecimento!", "Segura aí, quebrou o visor!", 0f, -0.4f, 12f, 4500L)
        "IMPACT" -> EmoReaction(EmoState.CRACKED, "Ai! Trincou tudo!", "Me enterra que agora deu ruim!", -0.3f, 0.2f, 10f, 4200L)
        else -> EmoReaction(EmoState.ANGRY, "Me bota no chão!", shakeLines.random(), 0.5f, 0f, 7.5f, 3200L)
    }

    fun danceReaction(): EmoReaction = EmoReaction(
        EmoState.DANCING, "Na pista!", "Muito espontânea, olha o passinho!", 0f, -0.1f, 4.5f, 6000L
    )

    fun ambientTick(state: JarbasSaveState): EmoReaction {
        if (state.status == LifeStatus.DEAD) {
            return EmoReaction(EmoState.CRACKED, "Modo falecimento", null, 0f, 0.4f, 0f, 6000L)
        }
        if (state.status == LifeStatus.SICK || state.status == LifeStatus.CRITICAL) {
            return EmoReaction(EmoState.SICK, "Cadê o remédio?", "Tô passando mal.", 0f, 0.4f, 1.5f, 4500L)
        }
        if (state.boredom > 75f) {
            return EmoReaction(EmoState.BORED, "Tédio de novela...", "Ninguém fala comigo aqui.", -0.7f, 0.2f, 0f, 4500L)
        }
        return when (Random.nextInt(4)) {
            0 -> EmoReaction(EmoState.CURIOUS, "De olho em tudo", null, -0.75f, -0.2f, 0f, 3000L)
            1 -> EmoReaction(EmoState.CURIOUS, "Fiscalizando", null, 0.75f, -0.1f, 0f, 3000L)
            2 -> EmoReaction(EmoState.SLEEPY, "zZz...", null, 0f, 0.55f, 0f, 4000L)
            else -> EmoReaction(EmoState.IDLE_SCAN, "Na escuta", null, 0f, 0f, 0f, 3200L)
        }
    }
}
