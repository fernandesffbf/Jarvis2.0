package com.jarbas.tamagotchi

object PokemonCombatEngine {
    fun catalogFor(element: ElementType): List<MoveSkill> = listOf(
        MoveSkill("m1", "Pulso Base", element, power = 35, unlockLevel = 1),
        MoveSkill("m2", "Guarda Tatica", ElementType.SOLAR, power = 0, isDefense = true, unlockLevel = 5),
        MoveSkill("m3", "Rajada Elemental", element, power = 62, unlockLevel = 12),
        MoveSkill("m4", "Quebra-Ritmo", ElementType.PSY, power = 50, unlockLevel = 24),
        MoveSkill("m5", "Nucleo Supremo", element, power = 95, unlockLevel = 45)
    )

    fun unlockedMoves(element: ElementType, level: Int): List<MoveSkill> =
        catalogFor(element).filter { it.unlockLevel <= level }

    fun multiplier(atk: ElementType, def: ElementType): Float = when (atk to def) {
        ElementType.ARC to ElementType.TIDE,
        ElementType.ELECTRIC to ElementType.TIDE,
        ElementType.SOLAR to ElementType.SHADOW,
        ElementType.SHADOW to ElementType.PSY -> 1.5f
        ElementType.TIDE to ElementType.ELECTRIC -> 0.7f
        else -> 1.0f
    }

    fun computeDamage(attackerLevel: Int, move: MoveSkill, defenderElement: ElementType, defending: Boolean): Int {
        if (move.isDefense) return 0
        val raw = (move.power * (1f + attackerLevel / 35f)) * multiplier(move.element, defenderElement)
        val finalDmg = if (defending) raw * 0.35f else raw
        return finalDmg.toInt().coerceAtLeast(5)
    }

    fun canHatchExtra(pet: PetSlotState, state: JarbasSaveState): Boolean =
        !pet.isCore && !pet.unlocked && state.status != LifeStatus.DEAD &&
            pet.maturityPoints >= 120 && state.streakDays >= 3
}
