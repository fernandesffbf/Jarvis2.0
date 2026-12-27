package com.jarbas.tamagotchi

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.jarbas.tamagotchi.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var store: JarbasAtomicStore
    private val engine = JarbasVitalEngine()
    private var state: JarbasSaveState = JarbasSaveState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        store = JarbasAtomicStore(this)
        val loaded = store.load()
        val elapsedMin = ((System.currentTimeMillis() - loaded.lastTickMs) / 60_000f).coerceAtLeast(0f)
        state = store.save(engine.applyElapsedMinutes(loaded, elapsedMin))
        render(state)

        binding.btnFeed.setOnClickListener {
            val next = state.copy(
                hunger = (state.hunger + 18f).coerceAtMost(100f),
                overfeedLoad = state.overfeedLoad + 22f,
                boredom = (state.boredom - 5f).coerceAtLeast(0f)
            )
            state = store.save(engine.awardCareXp(next, 45))
            render(state)
        }

        binding.btnWater.setOnClickListener {
            val next = state.copy(
                hydration = (state.hydration + 20f).coerceAtMost(100f),
                overhydrationLoad = state.overhydrationLoad + 24f
            )
            state = store.save(engine.awardCareXp(next, 40))
            render(state)
        }

        binding.btnClean.setOnClickListener {
            val passes = (state.cleanPassesRequired - 1).coerceAtLeast(0)
            val next = state.copy(
                cleanPassesRequired = passes,
                hygiene = (state.hygiene + 25f).coerceAtMost(100f),
                vomitTimerMin = 0f
            )
            state = store.save(engine.awardCareXp(next, 50))
            render(state)
        }
    }

    private fun render(s: JarbasSaveState) {
        val active = s.pets.firstOrNull { it.id == s.activePetId } ?: s.pets.first()
        binding.tvStatus.text = buildString {
            appendLine("${active.name} — Nv.${active.level}/${JarbasSaveState.MAX_LEVEL} (${s.status})")
            appendLine("Fome: ${s.hunger.toInt()}% | Agua: ${s.hydration.toInt()}% | Higiene: ${s.hygiene.toInt()}%")
            appendLine("Saude: ${s.health.toInt()}% | Tedio: ${s.boredom.toInt()}% | XP Hoje: ${s.dailyXpEarned}/${JarbasSaveState.DAILY_XP_CAP}")
            append("Sujeira passadas: ${s.cleanPassesRequired} | Hash: ${s.integrityHash}")
        }
    }
}
