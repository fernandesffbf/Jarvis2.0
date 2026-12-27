package com.jarbas.tamagotchi

import android.content.Context
import android.speech.tts.TextToSpeech
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class ApiProviderConfig(val name: String, val endpoint: String, val apiKey: String, val model: String)

class JarbasBrainRouter(private val context: Context) {
    private val memFile get() = File(context.filesDir, "jarbas_memory.json")
    private var tts: TextToSpeech? = null

    fun initTts(onReady: () -> Unit = {}) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("pt", "BR")
                tts?.setPitch(0.95f)
                tts?.setSpeechRate(1.03f)
                onReady()
            }
        }
    }

    fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarbas_utt")
    }

    fun rememberFact(key: String, value: String) {
        val obj = if (memFile.exists()) runCatching { JSONObject(memFile.readText()) }.getOrElse { JSONObject() } else JSONObject()
        obj.put(key, value)
        memFile.writeText(obj.toString())
    }

    fun askWithFallback(prompt: String, affinity: Int, providers: List<ApiProviderConfig>): String {
        for (p in providers) {
            if (p.apiKey.isBlank()) continue
            val reply = runCatching { callOpenAiCompatible(p, prompt) }.getOrNull()
            if (!reply.isNullOrBlank()) return reply
        }
        return offlineReply(prompt, affinity)
    }

    private fun callOpenAiCompatible(p: ApiProviderConfig, prompt: String): String {
        val conn = (URL(p.endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 8000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer ${p.apiKey}")
        }
        val body = JSONObject().apply {
            put("model", p.model)
            put("messages", org.json.JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        }.toString()
        conn.outputStream.use { it.write(body.toByteArray()) }
        val raw = conn.inputStream.bufferedReader().use { it.readText() }
        val choices = JSONObject(raw).optJSONArray("choices") ?: return ""
        return choices.optJSONObject(0)?.optJSONObject("message")?.optString("content") ?: ""
    }

    private fun offlineReply(prompt: String, affinity: Int): String = when {
        affinity < 25 -> "Modo offline ativo. E fala baixo, senhor — a afinidade tá no chão."
        prompt.contains("hora", true) -> "Modo offline: consulte o relógio do sistema ou peça um lembrete."
        else -> "Sem rede estável agora; registrei sua nota na memória local."
    }

    fun shutdown() = tts?.shutdown()
}
