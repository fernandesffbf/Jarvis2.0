package com.jarbas.tamagotchi

enum class LifeStatus { HEALTHY, SICK, CRITICAL, DEAD }
enum class ElementType { ARC, SHADOW, ELECTRIC, SOLAR, TIDE, PSY }
enum class RelationType { NEUTRAL, FRIEND, RIVAL, CRUSH, ENEMY }

data class MoveSkill(
    val id: String,
    val name: String,
    val element: ElementType,
    val power: Int,
    val isDefense: Boolean = false,
    val unlockLevel: Int = 1
)

data class PetSlotState(
    val id: String,
    val name: String,
    val element: ElementType,
    val isCore: Boolean = false,
    val unlocked: Boolean = false,
    val level: Int = 1,
    val xp: Long = 0L,
    val maturityPoints: Int = 0,
    val affinity: Int = 50,
    val relation: RelationType = RelationType.NEUTRAL,
    val equippedMoves: List<String> = emptyList()
)

data class JarbasSaveState(
    val createdAtMs: Long = System.currentTimeMillis(),
    val lastTickMs: Long = System.currentTimeMillis(),
    val activePetId: String = "jarbas_core",
    val status: LifeStatus = LifeStatus.HEALTHY,
    val hunger: Float = 85f,
    val hydration: Float = 85f,
    val hygiene: Float = 90f,
    val health: Float = 100f,
    val boredom: Float = 10f,
    val overfeedLoad: Float = 0f,
    val overhydrationLoad: Float = 0f,
    val peeTimerMin: Float = 0f,
    val poopTimerMin: Float = 0f,
    val vomitTimerMin: Float = 0f,
    val cleanPassesRequired: Int = 0,
    val streakDays: Int = 0,
    val totalActiveMinutes: Long = 0L,
    val dailyXpEarned: Int = 0,
    val dailyXpDateKey: String = "",
    val pets: List<PetSlotState> = defaultRoster(),
    val integrityHash: String = ""
) {
    companion object {
        const val MAX_LEVEL = 50
        const val MAX_EXTRA_PETS = 5
        const val DAILY_XP_CAP = 2200

        fun defaultRoster(): List<PetSlotState> = listOf(
            PetSlotState("jarbas_core", "J.A.R.B.A.S.", ElementType.ARC, isCore = true, unlocked = true),
            PetSlotState("extra_1", "Sentinela Noturno", ElementType.SHADOW),
            PetSlotState("extra_2", "Faisca Veloz", ElementType.ELECTRIC),
            PetSlotState("extra_3", "Bastiao Solar", ElementType.SOLAR),
            PetSlotState("extra_4", "Mare Caotica", ElementType.TIDE),
            PetSlotState("extra_5", "Eco Arcano", ElementType.PSY)
        )
    }
}
