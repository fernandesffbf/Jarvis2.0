package com.jarbas.tamagotchi

import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

object JarbasSyncBridge {
    fun exportCompactAccount(store: JarbasAtomicStore, state: JarbasSaveState): String {
        val payload = JSONObject().apply {
            put("v", 1)
            put("hash", store.computeHash(state))
            put("active", state.activePetId)
            put("streak", state.streakDays)
            put("mins", state.totalActiveMinutes)
            put("pets", org.json.JSONArray().apply {
                state.pets.forEach { p ->
                    put(JSONObject().put("id", p.id).put("lvl", p.level).put("xp", p.xp).put("un", p.unlocked))
                }
            })
        }.toString()
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(payload.toByteArray()) }
        return "JARBAS1:" + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun buildInviteLink(roomCode: String): String =
        "https://jarbas.local/room?code=$roomCode"
}
