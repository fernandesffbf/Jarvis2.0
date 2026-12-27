package com.jarbas.tamagotchi

class JarbasVitalEngine {

    companion object {
        const val DAILY_XP_CAP = 350
    }

    fun xpNeededForLevel(level: Int): Int {
        val safeLevel = level.coerceAtLeast(1)
        return 180 + (safeLevel * 95)
    }

    fun applyElapsedMinutes(state: JarbasSaveState, elapsedMinutes: Float): JarbasSaveState {
        if (elapsedMinutes <= 0f) return state
        if (state.status == LifeStatus.DEAD) {
            return state.copy(lastTickMs = System.currentTimeMillis())
        }

        val hungerDecay = elapsedMinutes * 0.14f
        val hydrationDecay = elapsedMinutes * 0.18f
        val hygieneDecay = elapsedMinutes * 0.10f
        val boredomGain = elapsedMinutes * 0.16f

        val nextHunger = (state.hunger - hungerDecay).coerceIn(0f, 100f)
        val nextHydration = (state.hydration - hydrationDecay).coerceIn(0f, 100f)
        val nextHygiene = (state.hygiene - hygieneDecay).coerceIn(0f, 100f)
        val nextBoredom = (state.boredom + boredomGain).coerceIn(0f, 100f)

        var nextHealth = state.health
        if (nextHunger < 20f || nextHydration < 20f || nextHygiene < 20f) {
            nextHealth = (nextHealth - elapsedMinutes * 0.08f).coerceIn(0f, 100f)
        } else if (nextHunger > 60f && nextHydration > 60f && nextHygiene > 60f) {
            nextHealth = (nextHealth + elapsedMinutes * 0.03f).coerceIn(0f, 100f)
        }

        val nextStatus = when {
            nextHealth <= 0f -> LifeStatus.DEAD
            nextHealth < 35f || nextHunger < 15f || nextHydration < 15f -> LifeStatus.CRITICAL
            nextHealth < 70f || nextHygiene < 30f -> LifeStatus.SICK
            else -> LifeStatus.HEALTHY
        }

        return state.copy(
            hunger = nextHunger,
            hydration = nextHydration,
            hygiene = nextHygiene,
            boredom = nextBoredom,
            health = nextHealth,
            status = nextStatus,
            totalActiveMinutes = state.totalActiveMinutes + elapsedMinutes.toLong(),
            lastTickMs = System.currentTimeMillis()
        )
    }

    fun awardCareXp(state: JarbasSaveState, baseXp: Int): JarbasSaveState {
        val remainingCap = (DAILY_XP_CAP - state.dailyXpEarned).coerceAtLeast(0)
        if (remainingCap <= 0 || baseXp <= 0) {
            return state.copy(lastTickMs = System.currentTimeMillis())
        }

        val grantedXp = baseXp.coerceAtMost(remainingCap)
        val nextDailyXp = state.dailyXpEarned + grantedXp

        val updatedPets = state.pets.map { pet ->
            if (pet.id != state.activePetId) {
                pet
            } else {
                var level = pet.level.coerceAtLeast(1)
                var xp = pet.xp + grantedXp

                while (level < JarbasSaveState.MAX_LEVEL) {
                    val needed = xpNeededForLevel(level)
                    if (xp >= needed) {
                        xp -= needed
                        level++
                    } else {
                        break
                    }
                }
                pet.copy(level = level, xp = xp)
            }
        }

        return state.copy(
            pets = updatedPets,
            dailyXpEarned = nextDailyXp,
            lastTickMs = System.currentTimeMillis()
        )
    }
}
