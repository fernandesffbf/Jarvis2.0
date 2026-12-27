package com.jarbas.tamagotchi

import android.content.Context

data class ShopItem(
    val id: String,
    val name: String,
    val category: String,
    val price: Int,
    val hungerGain: Float = 0f,
    val hydrationGain: Float = 0f,
    val hygieneGain: Float = 0f,
    val healthGain: Float = 0f,
    val boredomDrop: Float = 0f,
    val xpReward: Int = 10
)

data class GameQuest(
    val id: String,
    val title: String,
    val target: Int,
    val progress: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val claimed: Boolean = false
)

data class CharacterUnlock(
    val id: String,
    val name: String,
    val element: String,
    val unlockLevel: Int,
    val perk: String
)

class JarbasGameSystems(context: Context) {
    private val prefs = context.getSharedPreferences("jarbas_game_sys", Context.MODE_PRIVATE)

    val catalog: List<ShopItem> = listOf(
        ShopItem("agua_25", "Água Mineral (+25% sede)", "WATER", 15, hydrationGain = 25f, xpReward = 8),
        ShopItem("suco_45", "Energético Cítrico (+45% sede)", "WATER", 35, hydrationGain = 45f, boredomDrop = 10f, xpReward = 14),
        ShopItem("lanche_20", "Coxinha / Lanche (+20% fome)", "SNACK", 20, hungerGain = 20f, boredomDrop = 15f, xpReward = 10),
        ShopItem("prato_50", "Prato Executivo (+50% fome)", "FOOD", 45, hungerGain = 50f, healthGain = 5f, xpReward = 18),
        ShopItem("kit_med_40", "Cápsula Reparo (+40% saúde)", "MED", 50, healthGain = 40f, xpReward = 15),
        ShopItem("sabao_50", "Banho Ultrassônico (+50% hig.)", "CLEAN", 30, hygieneGain = 50f, boredomDrop = 8f, xpReward = 14)
    )

    val roster: List<CharacterUnlock> = listOf(
        CharacterUnlock("jarbas_mk1", "J.A.R.B.A.S. Mk-I", "Aço/Arco", 1, "Base equilibrada + fala offline"),
        CharacterUnlock("aegis_spark", "Aegis Spark", "Raio", 3, "+15% dano em batalha 3D"),
        CharacterUnlock("ignis_chibi", "Ignis Chibi", "Fogo", 6, "Magia ofensiva em área"),
        CharacterUnlock("chrono_mecha", "Chrono Mecha", "Tempo", 10, "Reduz queda de barras em 20%"),
        CharacterUnlock("omega_herm", "Dona Ômega", "Caos", 15, "Crítico alto + bronca máxima")
    )

    fun coins(): Int = prefs.getInt("coins", 80)

    fun addCoins(delta: Int): Int {
        val next = (coins() + delta).coerceAtLeast(0)
        prefs.edit().putInt("coins", next).apply()
        return next
    }

    fun itemCount(id: String): Int = prefs.getInt("inv_$id", 0)

    fun addItem(id: String, qty: Int = 1) {
        val next = (itemCount(id) + qty).coerceAtLeast(0)
        prefs.edit().putInt("inv_$id", next).apply()
    }

    fun buyItem(item: ShopItem): Pair<Boolean, String> {
        val current = coins()
        if (current < item.price) return false to "Faltam moedas ($current/${item.price})."
        addCoins(-item.price)
        addItem(item.id, 1)
        return true to "Comprou ${item.name} (x${itemCount(item.id)})."
    }

    fun incCareCount(): Int = incCounter("care_count")
    fun incChatCount(): Int = incCounter("chat_count")
    fun incBattlesWon(): Int = incCounter("battles_won")

    private fun incCounter(key: String): Int {
        val next = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, next).apply()
        return next
    }

    fun loadQuests(state: JarbasSaveState): List<GameQuest> {
        val cares = prefs.getInt("care_count", 0)
        val chats = prefs.getInt("chat_count", 0)
        val wins = prefs.getInt("battles_won", 0)
        return listOf(
            GameQuest("q_care", "Rotina do Mordomo: 3 cuidados", 3, cares.coerceAtMost(3), 45, 25, prefs.getBoolean("q_care_claimed", false)),
            GameQuest("q_chat", "Papo Reto Offline: 3 conversas", 3, chats.coerceAtMost(3), 40, 20, prefs.getBoolean("q_chat_claimed", false)),
            GameQuest("q_battle", "Arena 3D: vencer 1 batalha", 1, wins.coerceAtMost(1), 75, 45, prefs.getBoolean("q_battle_claimed", false)),
            GameQuest("q_survive", "Manter saúde >= 70%", 70, state.health.toInt().coerceAtMost(70), 50, 30, prefs.getBoolean("q_survive_claimed", false))
        )
    }

    fun claimQuest(quest: GameQuest): Pair<Boolean, String> {
        if (quest.claimed) return false to "Missão já resgatada."
        if (quest.progress < quest.target) return false to "Ainda não concluiu (${quest.progress}/${quest.target})."
        prefs.edit().putBoolean("${quest.id}_claimed", true).apply()
        addCoins(quest.rewardCoins)
        return true to "Resgatou +${quest.rewardCoins} moedas e +${quest.rewardXp} XP!"
    }

    fun rosterSummary(level: Int): String = roster.joinToString("\n") { c ->
        val status = if (level >= c.unlockLevel) "LIBERADO" else "Nv.${c.unlockLevel}"
        "• ${c.name} [${c.element}] — $status (${c.perk})"
    }

    fun offlineReply(prompt: String, state: JarbasSaveState): String {
        val p = prompt.trim().lowercase()
        return when {
            state.hunger < 30f -> "TÔ COM FOME! (${state.hunger.toInt()}%) Abre a loja e pega um lanche antes que eu grite."
            state.boredom > 75f -> "Tédio absurdo! Se não tiver missão ou batalha, vou fazer esse celular vibrar."
            "moeda" in p || "loja" in p -> "Você tem ${coins()} moedas. Cumpra missões ou vença na arena 3D."
            "personag" in p || "nivel" in p || "nível" in p -> {
                val lv = state.pets.firstOrNull { it.id == state.activePetId }?.level ?: 1
                val next = roster.firstOrNull { it.unlockLevel > lv }
                if (next != null) "Nível $lv. Próximo: ${next.name} no Nv.${next.unlockLevel}."
                else "Elenco completo desbloqueado!"
            }
            "magia" in p -> "Soltando pulso arcano na tela!"
            else -> "Offline ativo: Fome ${state.hunger.toInt()}%, Água ${state.hydration.toInt()}%, Higiene ${state.hygiene.toInt()}%, Saúde ${state.health.toInt()}%."
        }
    }
}
