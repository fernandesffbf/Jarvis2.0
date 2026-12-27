package com.jarbas.tamagotchi

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

class JarbasAtomicStore(private val context: Context) {
    private val mainFile get() = File(context.filesDir, "jarbas_state.json")
    private val tmpFile get() = File(context.filesDir, "jarbas_state.tmp")
    private val bakFile get() = File(context.filesDir, "jarbas_state.bak")

    fun computeHash(state: JarbasSaveState): String {
        val raw = "${state.activePetId}|${state.status}|${state.streakDays}|${state.totalActiveMinutes}|" +
            state.pets.joinToString(";") { "${it.id}:${it.level}:${it.xp}:${it.unlocked}" }
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }.take(16)
    }

    fun load(): JarbasSaveState {
        val loaded = readFile(mainFile) ?: readFile(bakFile) ?: JarbasSaveState()
        val expected = computeHash(loaded)
        return if (loaded.integrityHash.isNotEmpty() && loaded.integrityHash != expected) {
            loaded.copy(status = LifeStatus.SICK, integrityHash = expected)
        } else loaded
    }

    fun save(state: JarbasSaveState): JarbasSaveState {
        val signed = state.copy(
            lastTickMs = System.currentTimeMillis(),
            integrityHash = computeHash(state)
        )
        val json = toJson(signed).toString(2)
        context.filesDir.mkdirs()
        tmpFile.writeText(json)
        if (mainFile.exists()) mainFile.copyTo(bakFile, overwrite = true)
        tmpFile.renameTo(mainFile)
        return signed
    }

    private fun readFile(file: File): JarbasSaveState? {
        if (!file.exists()) return null
        return runCatching { fromJson(JSONObject(file.readText())) }.getOrNull()
    }

    private fun toJson(s: JarbasSaveState): JSONObject = JSONObject().apply {
        put("createdAtMs", s.createdAtMs)
        put("lastTickMs", s.lastTickMs)
        put("activePetId", s.activePetId)
        put("status", s.status.name)
        put("hunger", s.hunger)
        put("hydration", s.hydration)
        put("hygiene", s.hygiene)
        put("health", s.health)
        put("boredom", s.boredom)
        put("overfeedLoad", s.overfeedLoad)
        put("overhydrationLoad", s.overhydrationLoad)
        put("peeTimerMin", s.peeTimerMin)
        put("poopTimerMin", s.poopTimerMin)
        put("vomitTimerMin", s.vomitTimerMin)
        put("cleanPassesRequired", s.cleanPassesRequired)
        put("streakDays", s.streakDays)
        put("totalActiveMinutes", s.totalActiveMinutes)
        put("dailyXpEarned", s.dailyXpEarned)
        put("dailyXpDateKey", s.dailyXpDateKey)
        put("integrityHash", s.integrityHash)
        put("pets", JSONArray().apply {
            s.pets.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("element", p.element.name)
                    put("isCore", p.isCore)
                    put("unlocked", p.unlocked)
                    put("level", p.level)
                    put("xp", p.xp)
                    put("maturityPoints", p.maturityPoints)
                    put("affinity", p.affinity)
                    put("relation", p.relation.name)
                })
            }
        })
    }

    private fun fromJson(o: JSONObject): JarbasSaveState {
        val petsArr = o.optJSONArray("pets") ?: JSONArray()
        val pets = (0 until petsArr.length()).map { i ->
            val p = petsArr.getJSONObject(i)
            PetSlotState(
                id = p.optString("id"),
                name = p.optString("name"),
                element = ElementType.valueOf(p.optString("element", "ARC")),
                isCore = p.optBoolean("isCore", false),
                unlocked = p.optBoolean("unlocked", false),
                level = p.optInt("level", 1).coerceIn(1, JarbasSaveState.MAX_LEVEL),
                xp = p.optLong("xp", 0L),
                maturityPoints = p.optInt("maturityPoints", 0),
                affinity = p.optInt("affinity", 50).coerceIn(0, 100),
                relation = RelationType.valueOf(p.optString("relation", "NEUTRAL"))
            )
        }
        return JarbasSaveState(
            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
            lastTickMs = o.optLong("lastTickMs", System.currentTimeMillis()),
            activePetId = o.optString("activePetId", "jarbas_core"),
            status = LifeStatus.valueOf(o.optString("status", "HEALTHY")),
            hunger = o.optDouble("hunger", 85.0).toFloat(),
            hydration = o.optDouble("hydration", 85.0).toFloat(),
            hygiene = o.optDouble("hygiene", 90.0).toFloat(),
            health = o.optDouble("health", 100.0).toFloat(),
            boredom = o.optDouble("boredom", 10.0).toFloat(),
            overfeedLoad = o.optDouble("overfeedLoad", 0.0).toFloat(),
            overhydrationLoad = o.optDouble("overhydrationLoad", 0.0).toFloat(),
            peeTimerMin = o.optDouble("peeTimerMin", 0.0).toFloat(),
            poopTimerMin = o.optDouble("poopTimerMin", 0.0).toFloat(),
            vomitTimerMin = o.optDouble("vomitTimerMin", 0.0).toFloat(),
            cleanPassesRequired = o.optInt("cleanPassesRequired", 0),
            streakDays = o.optInt("streakDays", 0),
            totalActiveMinutes = o.optLong("totalActiveMinutes", 0L),
            dailyXpEarned = o.optInt("dailyXpEarned", 0),
            dailyXpDateKey = o.optString("dailyXpDateKey", ""),
            pets = if (pets.isEmpty()) JarbasSaveState.defaultRoster() else pets,
            integrityHash = o.optString("integrityHash", "")
        )
    }
}
