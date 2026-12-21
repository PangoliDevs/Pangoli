package com.pangoli.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.res.ResourcesCompat
import com.pangoli.app.MainActivity
import com.pangoli.app.R
import com.pangoli.app.data.PangoliPrefs
import com.pangoli.app.data.ThemeAccents
import com.pangoli.app.engine.CommandAutoCorrect
import com.pangoli.app.engine.PangoliAgentRules
import com.pangoli.app.engine.PangoliAiClient
import com.pangoli.app.engine.PangoliTools
import com.pangoli.app.engine.PangoliVoiceEngine
import com.pangoli.app.remote.PangoliRemote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DynamicIslandService : Service() {

    companion object {
        private const val CHANNEL_ID = "pangoli_island_channel"
        private const val NOTIF_ID = 1042
        private const val ACTION_START = "com.pangoli.app.ACTION_START_ISLAND"
        private const val ACTION_STOP = "com.pangoli.app.ACTION_STOP_ISLAND"
        private const val ACTION_COMMAND = "com.pangoli.app.ACTION_RUN_COMMAND"
        private const val EXTRA_COMMAND = "extra_command"

        fun start(context: Context) {
            val intent = Intent(context, DynamicIslandService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, DynamicIslandService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun runCommand(context: Context, command: String) {
            val intent = Intent(context, DynamicIslandService::class.java).apply {
                action = ACTION_COMMAND
                putExtra(EXTRA_COMMAND, command)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var prefs: PangoliPrefs
    private lateinit var voiceEngine: PangoliVoiceEngine
    private lateinit var cursorOverlay: PangoliCursorOverlay
    private var windowManager: WindowManager? = null
    private var islandView: LinearLayout? = null
    private var islandAppIcon: ImageView? = null
    private var islandLabel: TextView? = null
    private var islandWave: PangoliIslandWaveView? = null
    private var islandSpinner: ProgressBar? = null
    private var islandCloseBtn: TextView? = null
    private var islandActionBtn: View? = null
    private var islandReplyDivider: View? = null
    private var islandReplyScroll: ScrollView? = null
    private var islandReplyText: TextView? = null
    private var currentMode: String = "idle"
    private var currentAccentInt: Int = Color.parseColor("#FFD400")
    private var speechRecognizer: SpeechRecognizer? = null
    private var execJob: Job? = null
    private var retryCount = 0
    private var pendingFollowUpCommand: String? = null
    private var pendingGithubSkill: Triple<String, String, Int>? = null

    override fun onCreate() {
        super.onCreate()
        prefs = PangoliPrefs(applicationContext)
        voiceEngine = PangoliVoiceEngine(applicationContext, prefs)
        cursorOverlay = PangoliCursorOverlay(applicationContext)
        PangoliAccessibilityService.onCursorTarget = { x, y, click ->
            cursorOverlay.showAndMoveTo(x, y, click)
        }
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIF_ID, buildNotification("Pangoli Dynamic Island active"))

        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_COMMAND -> {
                val cmd = CommandAutoCorrect.normalize(intent.getStringExtra(EXTRA_COMMAND).orEmpty())
                showIslandOverlay()
                if (cmd.isNotBlank()) {
                    PangoliStateBus.setTranscript(cmd)
                    executeAutonomousCommand(cmd)
                }
            }
            else -> {
                retryCount = 0
                showIslandOverlay()
                if (prefs.conversationalMode) {
                    scope.launch {
                        updateIslandText("Hey, I'm listening", "Pangoli Conversational")
                        voiceEngine.speak("Hey, I'm listening") {
                            scope.launch { startVoiceMemoListening() }
                        }
                    }
                } else {
                    startVoiceMemoListening()
                }
            }
        }
        return START_STICKY
    }

    private fun showIslandOverlay() {
        PangoliStateBus.setIslandActive(true)
        if (!Settings.canDrawOverlays(this) || islandView != null) return

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val density = resources.displayMetrics.density
        val compact = prefs.islandCompactMode
        val accentInt = ThemeAccents.byId(prefs.accentColorId).hex.toInt()
        currentAccentInt = accentInt

        val pillRadius = 26f * density
        val pillColors = if (prefs.themeMode == "nightsky") {
            intArrayOf(
                Color.parseColor("#F0163063"),
                Color.parseColor("#EB09132B"),
                Color.parseColor("#F00E1E40")
            )
        } else {
            intArrayOf(
                Color.parseColor("#F0191917"),
                Color.parseColor("#EB0C0C0B"),
                Color.parseColor("#F0141412")
            )
        }
        val fillDrawable = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            pillColors
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = pillRadius
        }

        val insetPx = (1.5f * density).toInt()
        val strokeDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = (pillRadius - insetPx).coerceAtLeast(0f)
            setColor(Color.TRANSPARENT)
            setStroke((1.1f * density).toInt(), Color.parseColor("#73FFFFFF"))
        }

        val glassBg = LayerDrawable(arrayOf(fillDrawable, strokeDrawable)).apply {
            setLayerInset(1, insetPx, insetPx, insetPx, insetPx)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padH = (10 * density).toInt()
            val padV = (8 * density).toInt()
            setPadding(padH, padV, padH, padV)
            background = glassBg
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            elevation = 16f * density
            scaleX = 0.78f
            scaleY = 0.78f
            alpha = 0f
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (38 * density).toInt()
            )
        }

        // Left: Pangoli app icon (matches Opensky command bar icon slot)
        val iconView = ImageView(this).apply {
            setImageResource(R.drawable.ic_pangoli_launcher)
            val sz = (30 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                marginEnd = (9 * density).toInt()
            }
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 8f * density
                setColor(Color.parseColor("#111110"))
            }
            setOnClickListener {
                startActivity(Intent(this@DynamicIslandService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }

        val fontBold: Typeface? = runCatching {
            ResourcesCompat.getFont(this, R.font.plus_jakarta_sans_semibold)
        }.getOrNull()
        val fontReg: Typeface? = runCatching {
            ResourcesCompat.getFont(this, R.font.plus_jakarta_sans_regular)
        }.getOrNull()

        // Opensky 2-layer mountain-ridge voice waveform
        val waveView = PangoliIslandWaveView(this, accentInt).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                0,
                (26 * density).toInt(),
                1f
            ).apply {
                marginEnd = (8 * density).toInt()
            }
        }

        // Inline colored app logo shown right before text (e.g. [Chrome logo] Opening Chrome...)
        val appIconView = ImageView(this).apply {
            visibility = View.GONE
            val sz = (20 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                marginEnd = (6 * density).toInt()
            }
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
        }

        val label = TextView(this).apply {
            text = "Active · Tap to talk"
            setTextColor(Color.parseColor("#E6FFFFFF"))
            textSize = if (compact) 13f else 14f
            typeface = fontBold
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginEnd = (8 * density).toInt()
            }
            setOnClickListener {
                retryCount = 0
                startVoiceMemoListening()
            }
        }

        val spinner = ProgressBar(this).apply {
            visibility = View.GONE
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(accentInt)
            val sz = (20 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                marginEnd = (8 * density).toInt()
            }
        }

        val closeBtn = TextView(this).apply {
            text = "×"
            setTextColor(Color.parseColor("#E6FFFFFF"))
            textSize = 16f
            gravity = Gravity.CENTER
            visibility = View.GONE
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#24FFFFFF"))
            }
            val sz = (28 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                marginEnd = (6 * density).toInt()
            }
            setOnClickListener {
                if (currentMode == "reply") {
                    setIslandMode("idle", "Ask Pangoli...")
                } else {
                    stopSelf()
                }
            }
        }

        // Right primary round button: mathematically centered Accent Mic <-> White Stop square (zero font clipping)
        val actionBtn = View(this).apply {
            background = buildActionButtonDrawable(isStop = false, accentColor = accentInt)
            val sz = (30 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(sz, sz)
            setOnClickListener {
                if (currentMode == "listening" || currentMode == "working") {
                    execJob?.cancel()
                    speechRecognizer?.cancel()
                    stopSelf()
                } else {
                    retryCount = 0
                    startVoiceMemoListening()
                }
            }
        }

        topRow.addView(iconView)
        topRow.addView(waveView)
        topRow.addView(appIconView)
        topRow.addView(label)
        topRow.addView(spinner)
        topRow.addView(closeBtn)
        topRow.addView(actionBtn)

        val divider = View(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#1FFFFFFF"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (1 * density).toInt().coerceAtLeast(1)
            ).apply {
                topMargin = (7 * density).toInt()
                bottomMargin = (6 * density).toInt()
            }
        }

        val replyText = TextView(this).apply {
            text = ""
            setTextColor(Color.parseColor("#F5F5F2"))
            textSize = 13.5f
            typeface = fontReg
            setLineSpacing(2f * density, 1.15f)
            setPadding((6 * density).toInt(), 0, (6 * density).toInt(), (4 * density).toInt())
        }

        val replyScroll = ScrollView(this).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addView(replyText)
        }

        container.addView(topRow)
        container.addView(divider)
        container.addView(replyScroll)

        val screenWidthPx = resources.displayMetrics.widthPixels
        val targetWidth = if (compact) (screenWidthPx * 0.78f).toInt() else (screenWidthPx * 0.90f).toInt()
        val params = WindowManager.LayoutParams(
            targetWidth.coerceAtMost((368 * density).toInt()),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (10 * density).toInt()
        }

        windowManager?.addView(container, params)
        islandView = container
        islandAppIcon = appIconView
        islandLabel = label
        islandWave = waveView
        islandSpinner = spinner
        islandCloseBtn = closeBtn
        islandActionBtn = actionBtn
        islandReplyDivider = divider
        islandReplyScroll = replyScroll
        islandReplyText = replyText
        cursorOverlay.showIdle()
        setIslandMode("idle", "Active · Tap to talk")

        container.animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(320L)
            .setInterpolator(OvershootInterpolator(1.18f))
            .start()
    }

    private fun buildActionButtonDrawable(isStop: Boolean, accentColor: Int): LayerDrawable {
        val density = resources.displayMetrics.density
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (isStop) Color.WHITE else accentColor)
        }
        val inner = if (isStop) {
            // Crisp dark rounded square centered inside the 30dp white circle
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 2.5f * density
                setColor(Color.parseColor("#111110"))
            }
        } else {
            // Crisp dark capsule/dot mic icon centered inside the 30dp accent circle
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#111110"))
            }
        }
        val inset = if (isStop) (9.5f * density).toInt() else (10f * density).toInt()
        return LayerDrawable(arrayOf(bg, inner)).apply {
            setLayerInset(1, inset, inset, inset, inset)
        }
    }

    private fun resolveAppBadge(text: String): Pair<android.graphics.drawable.Drawable, String>? {
        val low = text.lowercase()
        val apps = listOf(
            Triple("chrome", "com.android.chrome", "#4285F4"),
            Triple("instagram", "com.instagram.android", "#E1306C"),
            Triple("insta", "com.instagram.android", "#E1306C"),
            Triple("roblox", "com.roblox.client", "#E2231A"),
            Triple("youtube", "com.google.android.youtube", "#FF0000"),
            Triple("whatsapp", "com.whatsapp", "#25D366"),
            Triple("tiktok", "com.zhiliaoapp.musically", "#FE2C55"),
            Triple("telegram", "org.telegram.messenger", "#26A5E4"),
            Triple("spotify", "com.spotify.music", "#1DB954"),
            Triple("edge", "com.microsoft.emmx", "#0078D4"),
            Triple("gmail", "com.google.android.gm", "#EA4335"),
            Triple("maps", "com.google.android.apps.maps", "#34A853"),
            Triple("facebook", "com.facebook.katana", "#1877F2"),
            Triple("twitter", "com.twitter.android", "#1DA1F2"),
            Triple("settings", "com.android.settings", "#607D8B"),
            Triple("camera", "com.android.camera", "#00BCD4")
        )
        val hit = apps.firstOrNull { low.contains(it.first) } ?: return null
        val realIcon = runCatching { packageManager.getApplicationIcon(hit.second) }.getOrNull()
        if (realIcon != null) return realIcon to hit.first
        val fallback = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(hit.third))
        }
        return fallback to hit.first
    }

    private fun updateAppBadge(text: String) {
        val view = islandAppIcon ?: return
        val match = resolveAppBadge(text)
        if (match != null && currentMode != "listening") {
            view.setImageDrawable(match.first)
            view.visibility = View.VISIBLE
        } else {
            view.visibility = View.GONE
        }
    }

    private fun setIslandMode(mode: String, title: String, reply: String? = null) {
        currentMode = mode
        updateAppBadge(title)
        when (mode) {
            "listening" -> {
                islandAppIcon?.visibility = View.GONE
                islandWave?.visibility = View.VISIBLE
                islandWave?.setListening(true)
                islandLabel?.visibility = View.GONE
                islandSpinner?.visibility = View.GONE
                islandCloseBtn?.visibility = View.GONE
                islandReplyDivider?.visibility = View.GONE
                islandReplyScroll?.visibility = View.GONE
                islandActionBtn?.background = buildActionButtonDrawable(isStop = true, accentColor = currentAccentInt)
            }
            "working" -> {
                islandWave?.setListening(false)
                islandWave?.visibility = View.GONE
                islandLabel?.visibility = View.VISIBLE
                islandLabel?.text = title
                islandSpinner?.visibility = View.VISIBLE
                islandCloseBtn?.visibility = View.GONE
                islandReplyDivider?.visibility = View.GONE
                islandReplyScroll?.visibility = View.GONE
                islandActionBtn?.background = buildActionButtonDrawable(isStop = true, accentColor = currentAccentInt)
            }
            "reply" -> {
                islandWave?.setListening(false)
                islandWave?.visibility = View.GONE
                islandLabel?.visibility = View.VISIBLE
                islandLabel?.text = "Active · Ask follow-up"
                islandSpinner?.visibility = View.GONE
                islandCloseBtn?.visibility = View.VISIBLE
                islandReplyDivider?.visibility = View.VISIBLE
                islandReplyScroll?.visibility = View.VISIBLE
                islandReplyText?.text = reply ?: title
                islandActionBtn?.background = buildActionButtonDrawable(isStop = false, accentColor = currentAccentInt)
            }
            else -> {
                islandWave?.setListening(false)
                islandWave?.visibility = View.GONE
                islandLabel?.visibility = View.VISIBLE
                islandLabel?.text = title.ifBlank { "Active · Tap to talk" }
                islandSpinner?.visibility = View.GONE
                islandCloseBtn?.visibility = View.VISIBLE
                islandReplyDivider?.visibility = View.GONE
                islandReplyScroll?.visibility = View.GONE
                islandActionBtn?.background = buildActionButtonDrawable(isStop = false, accentColor = currentAccentInt)
            }
        }
        PangoliStateBus.setStatus(reply ?: title)
    }

    private fun updateIslandText(text: String, sub: String? = null) {
        val low = text.lowercase()
        val sLow = sub?.lowercase().orEmpty()
        when {
            low.startsWith("listening") || low.startsWith("still listening") || low.startsWith("hey, i'm listening") ->
                setIslandMode("listening", text)
            low.endsWith("...") || sLow.startsWith("step ") || low.startsWith("opening ") ||
                low.startsWith("checking ") || low.startsWith("searching ") || low.startsWith("thinking") ->
                setIslandMode("working", text)
            low in listOf("ask pangoli...", "standby", "tap island to talk") ->
                setIslandMode("idle", text)
            else ->
                setIslandMode("reply", "Ask a follow-up...", reply = text)
        }
    }

    private fun animateWaveform(rmsDb: Float) {
        val isTalking = rmsDb > 2.2f
        val norm = if (isTalking) ((rmsDb - 1.5f) / 9.5f).coerceIn(0.08f, 1.0f) else 0f
        islandWave?.setLevel(norm)
    }

    private fun startVoiceMemoListening() {
        // Barge-in: immediately interrupt any active TTS before opening the mic
        if (voiceEngine.isSpeaking) {
            voiceEngine.stopSpeaking()
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateIslandText("Voice recognizer unavailable", "Tap to retry")
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    updateIslandText("Listening...", "Speak naturally")
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    animateWaveform(rmsdB)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    updateIslandText("Thinking...", "Processing voice")
                }

                override fun onError(error: Int) {
                    val isTransient = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    if (isTransient && (retryCount < 1 || prefs.conversationalMode)) {
                        retryCount++
                        if (retryCount <= 3) {
                            updateIslandText("Still listening...", "Say a command or × to stop")
                            scope.launch {
                                delay(350)
                                startVoiceMemoListening()
                            }
                            return
                        }
                    }
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Allow microphone first"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Check internet & tap"
                        else -> "Tap island to talk"
                    }
                    updateIslandText(msg, "Standby")
                }

                override fun onResults(results: Bundle?) {
                    retryCount = 0
        val candidates = results
            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            .orEmpty()
            .filter { it.isNotBlank() }
        val raw = candidates.firstOrNull { c ->
            val l = c.lowercase()
            listOf("instagram", "insta", "roblox", "chrome", "youtube", "whatsapp", "search", "play", "open", "latest", "copy", "link").any { l.contains(it) }
        } ?: candidates.firstOrNull().orEmpty()
        val corrected = PangoliAgentRules.applyCorrections(CommandAutoCorrect.normalize(raw), prefs)
                    if (corrected.isNotBlank()) {
                        val lower = corrected.lowercase()
                        // Capture persistent user corrections ("when I say X do Y", "not X use Y")
                        PangoliAgentRules.detectCorrection(corrected)?.let { (wrong, right) ->
                            prefs.addCorrection(wrong, right)
                            val reply = "Got it. Next time I'll use $right for $wrong."
                            scope.launch {
                                updateIslandText(reply, "Correction saved")
                                voiceEngine.speak(reply) {
                                    if (prefs.conversationalMode) scope.launch { startVoiceMemoListening() }
                                }
                            }
                            return
                        }
                        if (lower in listOf("stop", "bye", "goodbye", "cancel", "that's all", "nothing")) {
                            scope.launch {
                                updateIslandText("Okay, talk soon!", "Closing")
                                voiceEngine.speak("Okay, talk soon!") {
                                    stopSelf()
                                }
                            }
                            return
                        }
                        val combined = if (pendingFollowUpCommand != null) {
                            val base = pendingFollowUpCommand!!
                            pendingFollowUpCommand = null
                            "$base on $corrected"
                        } else {
                            corrected
                        }
                        PangoliStateBus.setTranscript(combined)
                        val lowCmd = combined.lowercase()

                        // Handle pending GitHub skill confirmation
                        if (pendingGithubSkill != null) {
                            val skill = pendingGithubSkill!!
                            pendingGithubSkill = null
                            val reply = if (lowCmd in listOf("yes", "yeah", "sure", "install", "install it", "ok", "okay")) {
                                prefs.addMemory("Saved GitHub skill ${skill.first} (${skill.second})")
                                "Saved skill ${skill.first}. Ready to use."
                            } else {
                                "Okay, skipped installing ${skill.first}."
                            }
                            scope.launch {
                                updateIslandText(reply, "GitHub Skill")
                                voiceEngine.speak(reply) {
                                    if (prefs.conversationalMode) scope.launch { startVoiceMemoListening() }
                                }
                            }
                            return
                        }

                        // Memory save / recall
                        val memMatch = Regex("^(?:remember|note|save to memory)\\s+(?:that\\s+)?(.+)$", RegexOption.IGNORE_CASE).find(combined)
                        if (memMatch != null) {
                            val fact = memMatch.groupValues[1].trim()
                            prefs.addMemory(fact)
                            val reply = "Remembered: $fact"
                            scope.launch {
                                updateIslandText(reply, "Memory saved")
                                voiceEngine.speak(reply) {
                                    if (prefs.conversationalMode) scope.launch { startVoiceMemoListening() }
                                }
                            }
                            return
                        }
                        if (lowCmd.contains("what did i tell you") || lowCmd.contains("what do you remember")) {
                            val reply = prefs.recallMemory(combined)
                            scope.launch {
                                updateIslandText(reply, "Memory")
                                voiceEngine.speak(reply) {
                                    if (prefs.conversationalMode) scope.launch { startVoiceMemoListening() }
                                }
                            }
                            return
                        }

                        // Internet diagnostics
                        if (lowCmd.contains("internet slow") || lowCmd.contains("why is my internet") || lowCmd.contains("check internet")) {
                            val reply = PangoliTools.diagnoseNetwork(applicationContext)
                            scope.launch {
                                updateIslandText(reply, "Network check")
                                voiceEngine.speak(reply) {
                                    if (prefs.conversationalMode) scope.launch { startVoiceMemoListening() }
                                }
                            }
                            return
                        }

                        // Silent front-camera vision check (no Camera app UI)
                        if (lowCmd.contains("what am i holding") || lowCmd.contains("how many calories") || lowCmd.contains("how much calories") || lowCmd.contains("look at this")) {
                            scope.launch {
                                updateIslandText("Checking camera...", "Vision")
                                val reply = PangoliTools.captureFrontCameraAndAnalyze(applicationContext, prefs, combined)
                                updateIslandText(reply, "Vision result")
                                voiceEngine.speak(reply) {
                                    if (prefs.conversationalMode) scope.launch { startVoiceMemoListening() }
                                }
                            }
                            return
                        }

                        // GitHub skill search & ask-before-install
                        if (lowCmd.contains("create a presentation") || lowCmd.contains("make a presentation") || lowCmd.contains("github skill")) {
                            scope.launch {
                                updateIslandText("Searching GitHub...", "Finding skill")
                                val found = PangoliTools.searchGithubSkill(combined)
                                val reply = if (found != null) {
                                    pendingGithubSkill = found
                                    "Found GitHub skill ${found.first} with ${found.third} stars. Want me to save and use it?"
                                } else {
                                    "Couldn't find a matching GitHub skill."
                                }
                                updateIslandText(reply, "GitHub Skill")
                                voiceEngine.speak(reply) {
                                    scope.launch { startVoiceMemoListening() }
                                }
                            }
                            return
                        }

                        // Route spoken commands directly to linked PC when user says "on pc" / "on laptop"
                        val pcTargetRegex = Regex("\\b(?:on|to)\\s+(?:my\\s+)?(?:pc|laptop|computer)\\b", RegexOption.IGNORE_CASE)
                        if (pcTargetRegex.containsMatchIn(combined) && prefs.linkedPcHost.isNotBlank() && prefs.linkedPcPin.isNotBlank()) {
                            val pcCmd = pcTargetRegex.replace(combined, "").trim()
                            scope.launch {
                                updateIslandText("Sending to PC...", pcCmd)
                                val res = PangoliRemote.sendToPc(prefs.linkedPcHost, prefs.linkedPcPin, pcCmd)
                                val reply = if (res.first) "Sent $pcCmd to your PC." else res.second
                                updateIslandText(reply, if (res.first) "PC linked" else "Remote error")
                                voiceEngine.speak(reply) {
                                    if (prefs.conversationalMode) {
                                        scope.launch {
                                            retryCount = 0
                                            startVoiceMemoListening()
                                        }
                                    }
                                }
                            }
                            return
                        }
                        executeAutonomousCommand(combined)
                    } else if (prefs.conversationalMode) {
                        startVoiceMemoListening()
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        // Streaming STT barge-in + live transcript preview
                        if (voiceEngine.isSpeaking) voiceEngine.stopSpeaking()
                        val liveText = PangoliAgentRules.applyCorrections(CommandAutoCorrect.normalize(partial), prefs)
                        islandLabel?.visibility = View.VISIBLE
                        islandLabel?.text = liveText
                        PangoliStateBus.setTranscript(liveText)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2300L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1900L)
        }
        speechRecognizer?.startListening(recognizerIntent)
    }

    private fun executeAutonomousCommand(command: String) {
        execJob?.cancel()
        execJob = scope.launch {
            val maxSteps = if (prefs.autoExecuteEnabled) 12 else 1
            val history = mutableListOf<String>()
            val feedbackLog = mutableListOf<String>()

            for (step in 0 until maxSteps) {
                val a11y = PangoliAccessibilityService.instance
                if (a11y != null && !a11y.hasActiveElements()) {
                    repeat(5) {
                        delay(400)
                        if (a11y.hasActiveElements()) return@repeat
                    }
                }
                val screenFpBefore = a11y?.screenFingerprint() ?: 0
                val screenSummary = a11y?.captureScreenSummary() ?: "Accessibility not enabled"
                val structuredCtx = PangoliAgentRules.buildStructuredContext(
                    prefs = prefs,
                    userCommand = command,
                    stepIndex = step,
                    screenFingerprint = screenFpBefore,
                    screenSummary = screenSummary,
                    feedbackLog = feedbackLog
                )
                updateIslandText("Step ${step + 1}...", command)

                val action = PangoliAiClient.planNextAction(
                    providerId = prefs.selectedProviderId,
                    baseUrl = prefs.baseUrl,
                    apiKey = prefs.apiKey,
                    model = prefs.modelName,
                    userCommand = command,
                    screenSummary = screenSummary,
                    stepIndex = step,
                    history = history,
                    structuredContext = structuredCtx
                )

                if (action.say.isNotBlank()) {
                    updateIslandText(action.say, "Step ${step + 1}")
                }

                if (action.action == "ask") {
                    pendingFollowUpCommand = command
                    voiceEngine.speak(action.say) {
                        scope.launch {
                            retryCount = 0
                            startVoiceMemoListening()
                        }
                    }
                    break
                }

                if (action.action == "done") {
                    val reply = if (prefs.conversationalMode) {
                        val base = action.say.ifBlank { "Done" }
                        if (base.endsWith("?")) base else "$base. Anything else?"
                    } else {
                        action.say.ifBlank { "Done" }
                    }
                    updateIslandText(reply, if (prefs.conversationalMode) "Conversational" else "Complete")
                    voiceEngine.speak(reply) {
                        if (prefs.conversationalMode) {
                            scope.launch {
                                retryCount = 0
                                startVoiceMemoListening()
                            }
                        }
                    }
                    break
                }

                if (a11y == null) {
                    updateIslandText("Enable Accessibility", "Required for taps")
                    break
                }

                val ok = when (action.action) {
                    "reply" -> {
                        val reply = action.say.ifBlank { "Done" }
                        setIslandMode("reply", "Ask a follow-up...", reply = reply)
                        voiceEngine.speak(reply) {
                            if (prefs.conversationalMode) {
                                scope.launch {
                                    retryCount = 0
                                    startVoiceMemoListening()
                                }
                            }
                        }
                        break
                    }
                    "open_app" -> {
                        val beforeFp = a11y.screenFingerprint()
                        val launched = a11y.openApp(action.target)
                        if (launched) {
                            repeat(6) {
                                delay(220)
                                if (a11y.screenFingerprint() != beforeFp) return@repeat
                            }
                        }
                        launched
                    }
                    "tap_ref" -> a11y.tapByRef(action.ref)
                    "tap_text" -> a11y.tapByText(action.target)
                    "tap_editable" -> a11y.tapEditable()
                    "tap_xy" -> a11y.tapAt(action.x, action.y)
                    "type_text" -> a11y.typeText(action.text, submit = action.submit)
                    "press_enter" -> a11y.pressEnter()
                    "scroll" -> a11y.scroll(action.target)
                    "back" -> a11y.pressBack()
                    "home" -> a11y.pressHome()
                    "recents" -> a11y.openRecents()
                    "notifications" -> a11y.openNotifications()
                    "wait" -> {
                        delay(700)
                        true
                    }
                    else -> false
                }
                val screenFpAfter = a11y.screenFingerprint()
                val screenChanged = screenFpAfter != screenFpBefore
                val targetLabel = action.ref.ifBlank { action.target.ifBlank { action.text } }
                history.add("Step $step: ${action.action}($targetLabel) -> $ok")
                feedbackLog.add("step=$step action=${action.action} target=$targetLabel ok=$ok screen_changed=$screenChanged")
                delay(420)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pangoli Voice Island",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(content: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Pangoli")
            .setContentText(content)
            .setSmallIcon(R.drawable.ic_pangoli_launcher)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        execJob?.cancel()
        speechRecognizer?.destroy()
        voiceEngine.release()
        cursorOverlay.hide()
        PangoliAccessibilityService.onCursorTarget = null
        islandView?.let { runCatching { windowManager?.removeView(it) } }
        islandView = null
        PangoliStateBus.setIslandActive(false)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
