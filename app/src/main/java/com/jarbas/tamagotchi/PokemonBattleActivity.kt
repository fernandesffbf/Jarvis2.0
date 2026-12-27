package com.jarbas.tamagotchi

import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.random.Random

class PokemonBattleActivity : AppCompatActivity() {
    private lateinit var store: JarbasAtomicStore
    private lateinit var gameSys: JarbasGameSystems
    private val engine = JarbasVitalEngine()
    private lateinit var state: JarbasSaveState

    private var playerHp = 100
    private var playerMaxHp = 100
    private var enemyHp = 100
    private var enemyMaxHp = 100
    private var battleOver = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = JarbasAtomicStore(this)
        gameSys = JarbasGameSystems(this)
        state = store.load()

        val active = state.pets.firstOrNull { it.id == state.activePetId } ?: state.pets.first()
        playerMaxHp = 90 + active.level * 12
        playerHp = playerMaxHp
        enemyMaxHp = 85 + active.level * 11
        enemyHp = enemyMaxHp

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 36, 24, 24)
        }
        val arena = BattleArena3DView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 620)
        }
        root.addView(arena)

        val tvHud = TextView(this).apply { textSize = 15f; setPadding(0, 18, 0, 12) }
        root.addView(tvHud)

        val movesBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(movesBox)

        fun refreshHud(log: String) {
            arena.setBattleHp(playerHp.toFloat() / playerMaxHp, enemyHp.toFloat() / enemyMaxHp)
            tvHud.text = "${active.name} (Nv.${active.level}) HP: $playerHp/$playerMaxHp | Rival HP: $enemyHp/$enemyMaxHp\n$log"
        }

        PokemonCombatEngine.unlockedMoves(active.element, active.level).forEach { move ->
            root.addView(Button(this).apply {
                text = "${move.name} (PWR ${move.power})"
                setOnClickListener {
                    if (battleOver) return@setOnClickListener
                    val dmg = (move.power / 2) + active.level * 3 + Random.nextInt(4, 11)
                    enemyHp = (enemyHp - dmg).coerceAtLeast(0)
                    arena.triggerAttack(true, floatArrayOf(0.22f, 0.78f, 0.98f))
                    if (enemyHp <= 0) {
                        battleOver = true
                        gameSys.incBattlesWon()
                        gameSys.addCoins(40)
                        state = store.save(engine.awardCareXp(state, 45))
                        refreshHud("Vitória! +40 moedas e +45 XP.")
                        return@setOnClickListener
                    }
                    val enemyDmg = 10 + active.level * 2 + Random.nextInt(2, 8)
                    playerHp = (playerHp - enemyDmg).coerceAtLeast(0)
                    arena.triggerAttack(false, floatArrayOf(0.95f, 0.28f, 0.35f))
                    if (playerHp <= 0) {
                        battleOver = true
                        state = store.save(state.copy(health = (state.health - 12f).coerceAtLeast(5f)))
                        refreshHud("Derrota! Saúde caiu.")
                    } else {
                        refreshHud("${move.name} (-$dmg) -> Rival revidou (-$enemyDmg).")
                    }
                }
            })
        }

        root.addView(Button(this).apply { text = "Voltar ao quarto"; setOnClickListener { finish() } })
        refreshHud("Batalha iniciada! Escolha um golpe.")
        setContentView(root)
    }
}
