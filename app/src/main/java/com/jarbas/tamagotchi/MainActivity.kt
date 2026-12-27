package com.jarbas.tamagotchi

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var store: JarbasAtomicStore
    private lateinit var logs: JarbasLogStore
    private lateinit var brain: JarbasBrainRouter
    private lateinit var stageView: JarbasStageView
    private val engine = JarbasVitalEngine()
    private val offlineChat by lazy { JarbasOfflineChat(this) }
    private var state: JarbasSaveState = JarbasSaveState()

    private val animHandler = Handler(Looper.getMainLooper())
    private val animRunnable = object : Runnable {
        override fun run() {
            stageView.stepAnimation()
            animHandler.postDelayed(this, 120L)
        }
    }

    private val prefs by lazy { getSharedPreferences("jarbas_prefs", Context.MODE_PRIVATE) }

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
        val swOnline = findViewById<Switch>(R.id.swOnlineMode)
        val etPrompt = findViewById<EditText>(R.id.etPrompt)

        swOnline.isChecked = prefs.getBoolean("online_mode", false)
        swOnline.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("online_mode", isChecked).apply()
            val msg = if (isChecked) "Modo Online ativado." else "Modo Offline ativado."
            stageView.updateState(state, msg, angry = 0)
            falarComVolume(msg)
        }

        val loaded = store.load()
        val elapsedMin = ((System.currentTimeMillis() - loaded.lastTickMs) / 60_000f).coerceAtLeast(0f)
        state = store.save(engine.applyElapsedMinutes(loaded, elapsedMin))
        render(tvStatus, state, "Pronto, senhor.")

        findViewById<Button>(R.id.btnAsk).setOnClickListener {
            val texto = etPrompt.text.toString().trim()
            val pergunta = if (texto.isEmpty()) "Oi Jarbas, tudo certo?" else texto
            brain.rememberFact("ultima_fala", pergunta)

            val onlineAtivo = swOnline.isChecked
            val providers = if (onlineAtivo) loadProviders() else emptyList()
            val affinity = (state.health / 2f).toInt().coerceIn(0, 100)

            Thread {
                val resposta = if (onlineAtivo && providers.isNotEmpty()) {
                    val onlineResp = brain.askWithFallback(pergunta, affinity, providers)
                    if (onlineResp.isBlank() || onlineResp.startsWith("ERRO", ignoreCase = true)) {
                        offlineChat.reply(pergunta, state)
                    } else {
                        onlineResp
                    }
                } else {
                    offlineChat.reply(pergunta, state)
                }

                runOnUiThread {
                    render(tvStatus, state, resposta)
                    falarComVolume(resposta)
                }
            }.start()
        }

        findViewById<Button>(R.id.btnApiConfig).setOnClickListener {
            val input = EditText(this).apply {
                setText(prefs.getString("api_list", "") ?: "")
                hint = "nome|https://.../chat/completions|chave|modelo"
                minLines = 4
            }
            AlertDialog.Builder(this)
                .setTitle("APIs manuais (1 por linha)")
                .setMessage("Formato: nome|endpoint|apiKey|model\nSe a 1a falhar, o app tenta a próxima.")
                .setView(input)
                .setPositiveButton("Salvar") { _, _ ->
                    prefs.edit().putString("api_list", input.text.toString()).apply()
                    stageView.updateState(state, "APIs salvas.", angry = 0)
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        findViewById<Button>(R.id.btnFeed).setOnClickListener {
            if (state.hunger >= 85f) {
                render(tvStatus, state, "Tô satisfeito agora.")
                return@setOnClickListener
            }
            stageView.focusZone(JarbasStageView.RoomZone.FRIDGE)
            val next = state.copy(
                hunger = (state.hunger + 10f).coerceAtMost(100f),
                overfeedLoad = (state.overfeedLoad + 15f).coerceAtMost(100f)
            )
            state = store.save(engine.awardCareXp(next, 12))
            render(tvStatus, state, "Comida guardada na dispensa.")
            falarComVolume("Comida recebida.")
        }

        findViewById<Button>(R.id.btnWater).setOnClickListener {
            if (state.hydration >= 85f) {
                render(tvStatus, state, "Já tô hidratado.")
                return@setOnClickListener
            }
            stageView.focusZone(JarbasStageView.RoomZone.FRIDGE)
            val next = state.copy(
                hydration = (state.hydration + 12f).coerceAtMost(100f),
                overhydrationLoad = (state.overhydrationLoad + 15f).coerceAtMost(100f)
            )
            state = store.save(engine.awardCareXp(next, 10))
            render(tvStatus, state, "Água reposta.")
            falarComVolume("Hidratação concluída.")
        }

        findViewById<Button>(R.id.btnClean).setOnClickListener {
            if (state.hygiene >= 80f && state.cleanPassesRequired <= 0) {
                render(tvStatus, state, "O quarto já tá limpo.")
                return@setOnClickListener
            }
            stageView.focusZone(JarbasStageView.RoomZone.BATH)
            val next = state.copy(
                cleanPassesRequired = (state.cleanPassesRequired - 1).coerceAtLeast(0),
                hygiene = (state.hygiene + 15f).coerceAtMost(100f),
                vomitTimerMin = 0f
            )
            state = store.save(engine.awardCareXp(next, 12))
            render(tvStatus, state, "Banho e limpeza feitos.")
            falarComVolume("Setor limpo.")
        }

        findViewById<Button>(R.id.btnMedicine).setOnClickListener {
            val needsMed = state.status == LifeStatus.SICK ||
                state.status == LifeStatus.CRITICAL ||
                state.health < 75f
            if (!needsMed) {
                render(tvStatus, state, "Tô saudável, não preciso de remédio.")
                return@setOnClickListener
            }
            stageView.focusZone(JarbasStageView.RoomZone.MEDS)
            val next = state.copy(
                health = (state.health + 20f).coerceAtMost(100f),
                status = if (state.status == LifeStatus.DEAD) LifeStatus.DEAD else LifeStatus.HEALTHY
            )
            state = store.save(next)
            render(tvStatus, state, "Remédio aplicado.")
            falarComVolume("Remédio aplicado.")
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

    private fun loadProviders(): List<ApiProviderConfig> {
        val raw = prefs.getString("api_list", "") ?: return emptyList()
        return raw.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { linha ->
                val p = linha.split("|")
                if (p.size >= 4) ApiProviderConfig(p[0].trim(), p[1].trim(), p[2].trim(), p[3].trim())
                else null
            }
    }

    private fun falarComVolume(texto: String) {
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (max / 2).coerceAtLeast(1), 0)
        }
        brain.speak(texto)
    }

    private fun render(tv: TextView, s: JarbasSaveState, speech: String? = null) {
        stageView.updateState(s, speech)
        val active = s.pets.firstOrNull { it.id == s.activePetId } ?: s.pets.first()
        val ageDays = s.totalActiveMinutes / 1440L
        val moves = PokemonCombatEngine.unlockedMoves(active.element, active.level)
            .joinToString(", ") { it.name }
        val modo = if (prefs.getBoolean("online_mode", false)) "ONLINE" else "OFFLINE"
        tv.text = buildString {
            appendLine("${active.name} - Nv.${active.level}/${JarbasSaveState.MAX_LEVEL} (${s.status}) | $modo | Idade: ${ageDays}d")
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
