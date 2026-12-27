package com.jarbas.tamagotchi

import android.content.Context
import kotlin.random.Random

class JarbasOfflineChat(context: Context) {
    private val prefs = context.getSharedPreferences("jarbas_offline_mem", Context.MODE_PRIVATE)

    private val fallbackMoods = mapOf(
        LifeStatus.DEAD to listOf(
            "Tô offline aqui... só um remédio ou reset pra me trazer de volta.",
            "Silêncio absoluto no setor. Sem sinal vital."
        ),
        LifeStatus.SICK to listOf(
            "Difícil puxar papo com a saúde em ${'$'}{hp}%. Cadê meu remédio?",
            "Tô meio bugado hoje, senhor. Dá uma olhada no meu status."
        ),
        LifeStatus.CRITICAL to listOf(
            "No limite! Fome, sede ou sujeira já tão pegando.",
            "Se não cuidar agora, eu apago de vez."
        ),
        LifeStatus.HEALTHY to listOf(
            "Tô na escuta, senhor. Manda o papo.",
            "Pode falar — mesmo sem internet eu não te deixo na mão.",
            "E aí, vai conversar sério ou só veio testar minha paciência?"
        )
    )

    fun remember(key: String, value: String) {
        prefs.edit().putString(key, value.take(180)).apply()
    }

    fun reply(prompt: String, state: JarbasSaveState): String {
        val clean = prompt.trim()
        val lower = clean.lowercase()

        // Guarda nome se o usuário disser "meu nome é ..."
        Regex("(?:meu nome [eé]|me chama de)\\s+([a-zà-ú0-9_-]{2,24})", RegexOption.IGNORE_CASE)
            .find(clean)?.groupValues?.getOrNull(1)?.let { remember("user_name", it) }

        val userName = prefs.getString("user_name", null)
        val hp = state.health.toInt()
        val hunger = state.hunger.toInt()
        val water = state.hydration.toInt()
        val hygiene = state.hygiene.toInt()

        if (lower.contains("qual meu nome") || lower.contains("quem sou eu")) {
            return if (userName != null) "Você é $userName, ué. Tá achando que eu tenho memória de peixe?"
            else "Você ainda não me disse seu nome. Manda um 'meu nome é ...'."
        }

        if (lower.contains("status") || lower.contains("como vc ta") || lower.contains("como você tá") || lower.contains("tudo bem")) {
            val alerta = when {
                hunger < 35 -> "Tô com fome ($hunger%)."
                water < 35 -> "A sede tá batendo ($water%)."
                hygiene < 40 -> "O setor tá pedindo limpeza ($hygiene%)."
                else -> "Tudo nos conformes."
            }
            return "Fome $hunger%, água $water%, higiene $hygiene%, saúde $hp%. $alerta"
        }

        if (lower.contains("fome") || lower.contains("comer")) {
            return "Minha fome tá em $hunger%. Se quiser me agradar, já sabe onde é o botão."
        }

        if (lower.contains("agua") || lower.contains("água") || lower.contains("sede")) {
            return "Hidratação em $water%. Não me deixa secar."
        }

        if (lower.contains("piada") || lower.contains("gracinha") || lower.contains("dona herminia") || lower.contains("hermínia")) {
            return listOf(
                "Eu faço o sistema rodar, limpo a bagunça e ainda ouço desaforo. Tá achando que sou estagiário?",
                "Se eu travar hoje, não é bug — é indignação.",
                "Respeita o mecha, que sem mim essa tela não faz nem cócegas."
            ).random()
        }

        if (lower.contains("oi") || lower.contains("olá") || lower.contains("ola") || lower.contains("eai") || lower.contains("e aí")) {
            val quem = userName?.let { ", $it" } ?: ", senhor"
            return "Opa$quem! Modo offline ativo e sem preguiça. O que manda?"
        }

        val lastKey = "last_offline_reply"
        val pool = fallbackMoods[state.status] ?: fallbackMoods.getValue(LifeStatus.HEALTHY)
        val last = prefs.getString(lastKey, "")
        val chosen = pool.filter { it != last }.randomOrNull() ?: pool.first()
        prefs.edit().putString(lastKey, chosen).apply()

        val raw = chosen
            .replace("\${'$'}{hp}", hp.toString())
        return if (Random.nextInt(5) == 0 && userName != null) "$userName: $raw" else raw
    }
}
