package com.jarbas.tamagotchi

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class JarbasVitalEngine {

    fun xpForNextLevel(level: Int): Long {
        val clamped = level.coerceIn(1, JarbasSaveState.MAX_LEVEL)
        return 450L + (clamped * clamped * 55L)
    }

    fun applyElapsedMinutes(state: JarbasSaveState, minutes: Float): JarbasSaveState {
        if (state.status == LifeStatus.DEAD || minutes <= 0f) return state
        val m = minutes.coerceAtMost(720f)
        val hunger = (state.hunger - m * 0.14f).coerceIn(0f, 100f)
        val hydration = (state.hydration - m * 0.18f).coerceIn(0f, 100f)
        val overfeed = (state.overfeedLoad - m * 0.25f).coerceAtLeast(0f)
        val overhydr = (state.overhydrationLoad - m * 0.30f).coerceAtLeast(0f)
        val boredom = (state.boredom + m * 0.22f).coerceIn(0f, 100f)

        var pee = state.peeTimerMin + m * 0.12f
        var poop = state.poopTimerMin + m * 0.08f
        var vomit = state.vomitTimerMin
        var passes = state.cleanPassesRequired

        if (pee >= 60f) { vomit += 20f; pee = 0f; passes += 1 }
        if (poop >= 90f) { passes += 2; poop = 0f }

        val dirtPenalty = (passes * 1.4f + if (vomit > 0f) 6f else 0f)
        val hygiene = (state.hygiene - m * 0.10f - dirtPenalty * 0.05f).coerceIn(0f, 100f)

        var health = state.health
        if (hunger <= 0f || hydration <= 0f) health -= m * 0.35f
        if (overfeed > 80f || overhydr > 80f) health -= m * 0.50f
        if (hygiene < 20f) health -= m * 0.20f
        health = health.coerceIn(0f, 100f)

        val status = when {
            health <= 0f -> LifeStatus.DEAD
            health < 25f -> LifeStatus.CRITICAL
            health < 60f || hygiene < 25f -> LifeStatus.SICK
            else -> LifeStatus.HEALTHY
        }

        return state.copy(
            hunger = hunger,
            hydration = hydration,
            hygiene = hygiene,
            health = health,
            boredom = boredom,
            overfeedLoad = overfeed,
            overhydrationLoad = overhydr,
            peeTimerMin = pee,
            poopTimerMin = poop,
            vomitTimerMin = vomit,
            cleanPassesRequired = passes,
            totalActiveMinutes = state.totalActiveMinutes + m.toLong(),
            status = status
        )
    }

    fun awardCareXp(state: JarbasSaveState, baseXp: Int, nowMs: Long = System.currentTimeMillis()): JarbasSaveState {
        if (state.status == LifeStatus.DEAD || state.status == LifeStatus.CRITICAL) return state
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
        val todayEarned = if (state.dailyXpDateKey == dayKey) state.dailyXpEarned else 0
        val allowed = (JarbasSaveState.DAILY_XP_CAP - todayEarned).coerceAtLeast(0)
        val granted = baseXp.coerceAtMost(allowed)
        if (granted <= 0) return state

        val updatedPets = state.pets.map { pet ->
            if (pet.id != state.activePetId || !pet.unlocked) pet
            else {
                var lvl = pet.level
                var xp = pet.xp + granted
                while (lvl < JarbasSaveState.MAX_LEVEL && xp >= xpForNextLevel(lvl)) {
                    xp -= xpForNextLevel(lvl)
                    lvl += 1
                }
                val mat = (pet.maturityPoints + granted / 25).coerceAtMost(1000)
                pet.copy(level = lvl, xp = xp, maturityPoints = mat)
            }
        }

        return state.copy(
            dailyXpDateKey = dayKey,
            dailyXpEarned = todayEarned + granted,
            pets = updatedPets
        )
    }
}
