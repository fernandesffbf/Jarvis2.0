package com.jarbas.tamagotchi

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var store: JarbasAtomicStore
    private lateinit var logs: JarbasLogStore
    private lateinit var brain: JarbasBrainRouter
    private lateinit var stageView: JarbasStageView
    private val engine = JarbasVitalEngine()
    private var state: JarbasSaveState = JarbasSaveState()

    private val animHandler = Handler(Looper.getMainLooper())
    private val animRunnable = object : Runnable {
        override fun run() {
            stageView.stepAnimation()
            animHandler.postDelayed(this, 120L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        store = JarbasAtomicStore(this)
        logs = JarbasLogStore(this)
        brain = JarbasBrainRouter(this).also { it.initTts() }
        stageView = findViewById(R.id.stageView)

        Thread.setDefaultUncaughtExceptionHandler { _, t -> logs.append("CRASH", t) }

        val perms = mutableListOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        requestPermissions(perms.toTypedArray(), 101)

        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val loaded = store.load()
        val elapsedMin = ((System.currentTimeMillis() - loaded.lastTickMs) / 60_000f).coerceAtLeast(0f)
        state = store.save(engine.applyElapsedMinutes(loaded, elapsedMin))
        render(tvStatus, state)

        findViewById<Button>(R.id.btnFeed).setOnClickListener {
            val next = state.copy(
                hunger = (state.hunger + 18f).coerceAtMost(100f),
                overfeedLoad = state.overfeedLoad + 22f
            )
            state = store.save(engine.awardCareXp(next, 45))
            brain.speak("Comida recebida.")
            render(tvStatus, state)
        }

        findViewById<Button>(R.id.btnWater).setOnClickListener {
            val next = state.copy(
                hydration = (state.hydration + 20f).coerceAtMost(100f),
                overhydrationLoad = state.overhydrationLoad + 24f
            )
            state = store.save(engine.awardCareXp(next, 40))
            render(tvStatus, state)
        }

        findViewById<Button>(R.id.btnClean).setOnClickListener {
            val next = state.copy(
                cleanPassesRequired = (state.cleanPassesRequired - 1).coerceAtLeast(0),
                hygiene = (state.hygiene + 25f).coerceAtMost(100f),
                vomitTimerMin = 0f
            )
            state = store.save(engine.awardCareXp(next, 50))
            render(tvStatus, state)
        }

        findViewById<Button>(R.id.btnMedicine).setOnClickListener {
            val next = state.copy(
                health = (state.health + 30f).coerceAtMost(100f),
                status = if (state.status == LifeStatus.DEAD) LifeStatus.DEAD else LifeStatus.HEALTHY
            )
            state = store.save(next)
            render(tvStatus, state)
        }

        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } else {
                val svc = Intent(this, OverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(svc)
                } else {
                    startService(svc)
                }
            }
        }

        findViewById<Button>(R.id.btnCamera).setOnClickListener {
            startActivity(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
        }

        findViewById<Button>(R.id.btnExport).setOnClickListener {
            val code = JarbasSyncBridge.exportCompactAccount(store, state)
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("jarbas", code))
            tvStatus.text = "Conta copiada (${code.length} chars)\n\n" + tvStatus.text
        }

        findViewById<Button>(R.id.btnLogs).setOnClickListener {
            tvStatus.text = logs.readTail()
        }
    }

    private fun render(tv: TextView, s: JarbasSaveState) {
        stageView.updateState(s)
        val active = s.pets.firstOrNull { it.id == s.activePetId } ?: s.pets.first()
        val ageDays = s.totalActiveMinutes / 1440L
        val moves = PokemonCombatEngine.unlockedMoves(active.element, active.level)
            .joinToString(", ") { it.name }
        tv.text = buildString {
            appendLine("${active.name} - Nv.${active.level}/${JarbasSaveState.MAX_LEVEL} (${s.status}) | Idade: ${ageDays}d")
            appendLine("Fome: ${s.hunger.toInt()}% | Agua: ${s.hydration.toInt()}% | Higiene: ${s.hygiene.toInt()}%")
            appendLine("Saude: ${s.health.toInt()}% | Tedio: ${s.boredom.toInt()}% | XP Hoje: ${s.dailyXpEarned}/${JarbasSaveState.DAILY_XP_CAP}")
            appendLine("Golpes: $moves")
            append("Hash: ${s.integrityHash}")
        }
    }

    override fun onResume() {
        super.onResume()
        animHandler.post(animRunnable)
    }

    override fun onPause() {
        animHandler.removeCallbacks(animRunnable)
        super.onPause()
    }

    override fun onDestroy() {
        animHandler.removeCallbacksAndMessages(null)
        brain.shutdown()
        super.onDestroy()
    }
}
