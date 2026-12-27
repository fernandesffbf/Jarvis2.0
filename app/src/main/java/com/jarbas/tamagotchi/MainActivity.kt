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
import android.os.VibrationEffect
import android.os.Vibrator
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
    private val gameSys by lazy { JarbasGameSystems(this) }
    private var state: JarbasSaveState = JarbasSaveState()

    private val animHandler = Handler(Looper.getMainLooper())
    private val animRunnable = object : Runnable {
        override fun run() {
            stageView.stepAnimation()
            checkPhysicalReactions()
            animHandler.postDelayed(this, 180L)
        }
    }
    private var lastBoredVibMs = 0L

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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) perms.add(Manifest.permission.POST_NOTIFICATIONS)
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

        findViewById<Button>(R.id.btnMagic).setOnClickListener {
            stageView.triggerMagic()
            falarComVolume("Pulso arcano ativado!")
        }

        findViewById<Button>(R.id.btnShop).setOnClickListener {
            val labels = gameSys.catalog.map { "${it.name} — ${it.price} moedas (x${gameSys.itemCount(it.id)})" }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Loja (Moedas: ${gameSys.coins()})")
                .setItems(labels) { _, idx ->
                    val item = gameSys.catalog[idx]
                    val (ok, msg) = gameSys.buyItem(item)
                    if (ok && gameSys.itemCount(item.id) > 0) {
                        val applied = applyShopItemIfNeeded(item)
                        render(tvStatus, state, applied)
                    } else {
                        render(tvStatus, state, msg)
                    }
                }.show()
        }

        findViewById<Button>(R.id.btnQuests).setOnClickListener {
            val quests = gameSys.loadQuests(state)
            val labels = quests.map {
                val tag = if (it.claimed) "[RESGATADA]" else "${it.progress}/${it.target}"
                "${it.title} $tag (+${it.rewardCoins}m, +${it.rewardXp}XP)"
            }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Missões")
                .setItems(labels) { _, idx ->
                    val q = quests[idx]
                    val (ok, msg) = gameSys.claimQuest(q)
                    if (ok) {
                        state = store.save(engine.awardCareXp(state, q.rewardXp))
                    }
                    render(tvStatus, state, msg)
                }.show()
        }

        findViewById<Button>(R.id.btnRoster).setOnClickListener {
            val active = state.pets.firstOrNull { it.id == state.activePetId } ?: state.pets.first()
            AlertDialog.Builder(this)
                .setTitle("Elenco (Nv.${active.level})")
                .setMessage(gameSys.rosterSummary(active.level))
                .setPositiveButton("OK", null)
                .show()
        }

        findViewById<Button>(R.id.btnBattle).setOnClickListener {
            startActivity(Intent(this, PokemonBattleActivity::class.java))
        }

        findViewById<Button>(R.id.btnAsk).setOnClickListener {
            val texto = etPrompt.text.toString().trim()
            val pergunta = if (texto.isEmpty()) "Oi Jarbas, tudo certo?" else texto
            gameSys.incChatCount()

            if ("magia" in pergunta.lowercase()) stageView.triggerMagic()
            if ("danç" in pergunta.lowercase() || "dance" in pergunta.lowercase()) {
                val dance = EmoReactionEngine.danceReaction()
                render(tvStatus, state, dance.speechText)
                falarComVolume(dance.speechText ?: dance.bubbleText)
                return@setOnClickListener
            }

            val onlineAtivo = swOnline.isChecked
            val providers = if (onlineAtivo) loadProviders() else emptyList()
            val affinity = (state.health / 2f).toInt().coerceIn(0, 100)

            Thread {
                val resposta = if (onlineAtivo && providers.isNotEmpty()) {
                    val onlineResp = brain.askWithFallback(pergunta, affinity, providers)
                    if (onlineResp.isBlank() || onlineResp.startsWith("ERRO", ignoreCase = true)) {
                        gameSys.offlineReply(pergunta, state)
                    } else onlineResp
                } else gameSys.offlineReply(pergunta, state)

                runOnUiThread {
                    render(tvStatus, state, resposta)
                    falarComVolume(resposta)
                }
            }.start()
        }

        findViewById<Button>(R.id.btnApiConfig).setOnClickListener {
            val input = EditText(this).apply { setText(prefs.getString("api_list", "") ?: ""); minLines = 4 }
            AlertDialog.Builder(this).setTitle("APIs manuais").setView(input)
                .setPositiveButton("Salvar") { _, _ -> prefs.edit().putString("api_list", input.text.toString()).apply() }
                .setNegativeButton("Cancelar", null).show()
        }

        findViewById<Button>(R.id.btnFeed).setOnClickListener {
            if (state.hunger >= 85f) { render(tvStatus, state, "Tô satisfeito agora."); return@setOnClickListener }
            stageView.focusZone(JarbasStageView.RoomZone.FRIDGE)
            gameSys.incCareCount()
            state = store.save(engine.awardCareXp(state.copy(hunger = (state.hunger + 10f).coerceAtMost(100f)), 12))
            render(tvStatus, state, "Comida recebida.")
            falarComVolume("Comida recebida.")
        }

        findViewById<Button>(R.id.btnWater).setOnClickListener {
            if (state.hydration >= 85f) { render(tvStatus, state, "Já tô hidratado."); return@setOnClickListener }
            stageView.focusZone(JarbasStageView.RoomZone.FRIDGE)
            gameSys.incCareCount()
            state = store.save(engine.awardCareXp(state.copy(hydration = (state.hydration + 12f).coerceAtMost(100f)), 10))
            render(tvStatus, state, "Água reposta.")
            falarComVolume("Hidratação concluída.")
        }

        findViewById<Button>(R.id.btnClean).setOnClickListener {
            if (state.hygiene >= 80f && state.cleanPassesRequired <= 0) { render(tvStatus, state, "O quarto já tá limpo."); return@setOnClickListener }
            stageView.focusZone(JarbasStageView.RoomZone.BATH)
            gameSys.incCareCount()
            state = store.save(engine.awardCareXp(state.copy(hygiene = (state.hygiene + 15f).coerceAtMost(100f), cleanPassesRequired = 0), 12))
            render(tvStatus, state, "Banho feito.")
            falarComVolume("Setor limpo.")
        }

        findViewById<Button>(R.id.btnMedicine).setOnClickListener {
            val needsMed = state.status == LifeStatus.SICK || state.status == LifeStatus.CRITICAL || state.health < 75f
            if (!needsMed) { render(tvStatus, state, "Tô saudável, não preciso de remédio."); return@setOnClickListener }
            stageView.focusZone(JarbasStageView.RoomZone.MEDS)
            state = store.save(state.copy(health = (state.health + 20f).coerceAtMost(100f), status = LifeStatus.HEALTHY))
            render(tvStatus, state, "Remédio aplicado.")
            falarComVolume("Remédio aplicado.")
        }

        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                val svc = Intent(this, OverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)
            }
        }

        findViewById<Button>(R.id.btnCamera).setOnClickListener { startActivity(Intent(MediaStore.ACTION_IMAGE_CAPTURE)) }

        findViewById<Button>(R.id.btnExport).setOnClickListener {
            val code = JarbasSyncBridge.exportCompactAccount(store, state)
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("jarbas", code))
            tvStatus.text = "Conta copiada (${code.length} chars)\n\n" + tvStatus.text
        }

        findViewById<Button>(R.id.btnLogs).setOnClickListener { tvStatus.text = logs.readTail() }
    }

    private fun applyShopItemIfNeeded(item: ShopItem): String {
        val needed = when (item.category) {
            "WATER" -> state.hydration < 90f
            "FOOD", "SNACK" -> state.hunger < 90f
            "CLEAN" -> state.hygiene < 90f
            "MED" -> state.health < 90f || state.status != LifeStatus.HEALTHY
            else -> true
        }
        if (!needed) return "Guardado no inventário (barra já alta)."
        gameSys.addItem(item.id, -1)
        val next = state.copy(
            hunger = (state.hunger + item.hungerGain).coerceAtMost(100f),
            hydration = (state.hydration + item.hydrationGain).coerceAtMost(100f),
            hygiene = (state.hygiene + item.hygieneGain).coerceAtMost(100f),
            health = (state.health + item.healthGain).coerceAtMost(100f),
            boredom = (state.boredom - item.boredomDrop).coerceAtLeast(0f)
        )
        state = store.save(engine.awardCareXp(next, item.xpReward))
        return "Usou ${item.name}!"
    }

    private fun checkPhysicalReactions() {
        val now = System.currentTimeMillis()
        if (state.hunger < 30f && now % 12_000L < 220L) {
            stageView.triggerScream()
        }
        if ((state.status == LifeStatus.CRITICAL || state.hunger < 15f) && now % 18_000L < 220L) {
            stageView.triggerPoopThrow()
        }
        if (state.boredom > 75f && now - lastBoredVibMs > 20_000L) {
            lastBoredVibMs = now
            runCatching {
                @Suppress("DEPRECATION")
                val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
                }
            }
        }
    }

    private fun loadProviders(): List<ApiProviderConfig> =
        (prefs.getString("api_list", "") ?: "").lines().mapNotNull { linha ->
            val p = linha.split("|")
            if (p.size >= 4) ApiProviderConfig(p[0].trim(), p[1].trim(), p[2].trim(), p[3].trim()) else null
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
        val angry = if (s.hunger < 25f || s.health < 35f) 2 else 0
        stageView.updateState(s, speech, angry = angry)
        val active = s.pets.firstOrNull { it.id == s.activePetId } ?: s.pets.first()
        val modo = if (prefs.getBoolean("online_mode", false)) "ONLINE" else "OFFLINE"
        tv.text = buildString {
            appendLine("${active.name} - Nv.${active.level}/${JarbasSaveState.MAX_LEVEL} (${s.status}) | $modo | Moedas: ${gameSys.coins()}")
            appendLine("Fome: ${s.hunger.toInt()}% | Água: ${s.hydration.toInt()}% | Higiene: ${s.hygiene.toInt()}%")
            appendLine("Saúde: ${s.health.toInt()}% | Tédio: ${s.boredom.toInt()}% | XP Hoje: ${s.dailyXpEarned}/${JarbasVitalEngine.DAILY_XP_CAP}")
            append("Hash: ${s.integrityHash}")
        }
    }

    override fun onResume() { super.onResume(); animHandler.post(animRunnable) }
    override fun onPause() { animHandler.removeCallbacks(animRunnable); super.onPause() }
    override fun onDestroy() { animHandler.removeCallbacksAndMessages(null); brain.shutdown(); super.onDestroy() }
}
