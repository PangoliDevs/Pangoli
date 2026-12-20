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
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.res.ResourcesCompat
import com.pangoli.app.MainActivity
import com.pangoli.app.R
import com.pangoli.app.data.PangoliPrefs
import com.pangoli.app.data.ThemeAccents
import com.pangoli.app.engine.CommandAutoCorrect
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
    private var islandLabel: TextView? = null
    private var islandSubLabel: TextView? = null
    private val waveBars = mutableListOf<View>()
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

        val pillRadius = 32f * density
        val fillDrawable = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#E61C1C1A"),
                Color.parseColor("#D90B0B0B"),
                Color.parseColor("#E6151513")
            )
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = pillRadius
        }

        val insetPx = (1.5f * density).toInt()
        val strokeDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = (pillRadius - insetPx).coerceAtLeast(0f)
            setColor(Color.TRANSPARENT)
            setStroke((1.2f * density).toInt(), Color.parseColor("#99FFFFFF"))
        }

        val glassBg = LayerDrawable(arrayOf(fillDrawable, strokeDrawable)).apply {
            setLayerInset(1, insetPx, insetPx, insetPx, insetPx)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val padH = (18 * density).toInt()
            val padV = (12 * density).toInt()
            setPadding(padH, padV, padH, padV)
            background = glassBg
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            elevation = 16f * density
            scaleX = 0.72f
            scaleY = 0.72f
            alpha = 0f
        }

        val waveRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        waveBars.clear()
        val barHeights = listOf(12, 22, 15, 24, 14)
        barHeights.forEach { dpH ->
            val bar = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 4f * density
                    setColor(accentInt)
                }
                layoutParams = LinearLayout.LayoutParams(
                    (4f * density).toInt(),
                    (dpH * density).toInt()
                ).apply {
                    marginEnd = (3.5f * density).toInt()
                }
            }
            waveBars.add(bar)
            waveRow.addView(bar)
        }

        val fontBold: Typeface? = runCatching {
            ResourcesCompat.getFont(this, R.font.plus_jakarta_sans_semibold)
        }.getOrNull()
        val fontReg: Typeface? = runCatching {
            ResourcesCompat.getFont(this, R.font.plus_jakarta_sans_regular)
        }.getOrNull()

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginStart = (12 * density).toInt()
                marginEnd = (10 * density).toInt()
            }
            setOnClickListener {
                retryCount = 0
                startVoiceMemoListening()
            }
        }

        val label = TextView(this).apply {
            text = "Listening..."
            setTextColor(Color.WHITE)
            textSize = if (compact) 13f else 14f
            typeface = fontBold
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val subLabel = TextView(this).apply {
            text = "Pangoli Island"
            setTextColor(Color.parseColor("#B8B8B0"))
            textSize = 11f
            typeface = fontReg
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        textCol.addView(label)
        textCol.addView(subLabel)

        val closeBtn = TextView(this).apply {
            text = "×"
            setTextColor(Color.parseColor("#E6FFFFFF"))
            textSize = 18f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#26FFFFFF"))
            }
            val size = (30 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size)
            setOnClickListener { stopSelf() }
        }

        container.addView(waveRow)
        container.addView(textCol)
        container.addView(closeBtn)

        val screenWidthPx = resources.displayMetrics.widthPixels
        val targetWidth = if (compact) (screenWidthPx * 0.72f).toInt() else (screenWidthPx * 0.90f).toInt()
        val params = WindowManager.LayoutParams(
            targetWidth.coerceAtMost((365 * density).toInt()),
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
        islandLabel = label
        islandSubLabel = subLabel
        cursorOverlay.showIdle()
        animateWaveform(-5f) // Start flat idle dots until voice is detected

        // iOS spring expand entrance
        container.animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(380L)
            .setInterpolator(OvershootInterpolator(1.25f))
            .start()
    }

    private fun updateIslandText(text: String, sub: String? = null) {
        islandLabel?.text = text
        if (sub != null) islandSubLabel?.text = sub
        PangoliStateBus.setStatus(text)
    }

    private fun animateWaveform(rmsDb: Float) {
        val density = resources.displayMetrics.density
        // Only move waveform bars when real voice energy exceeds ambient noise floor
        val isTalking = rmsDb > 2.2f
        val norm = if (isTalking) ((rmsDb - 1.5f) / 9.5f).coerceIn(0.25f, 1.0f) else 0f
        val pattern = listOf(0.55f, 1.0f, 0.72f, 0.92f, 0.48f)
        waveBars.forEachIndexed { index, bar ->
            val h = if (isTalking) {
                ((5f + 20f * norm * pattern[index % pattern.size]) * density).toInt()
            } else {
                (4.5f * density).toInt() // Flat idle dot when silent
            }
            bar.layoutParams = (bar.layoutParams as LinearLayout.LayoutParams).apply { height = h }
            bar.requestLayout()
        }
    }

    private fun startVoiceMemoListening() {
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
                    val raw = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    val corrected = CommandAutoCorrect.normalize(raw)
                    if (corrected.isNotBlank()) {
                        val lower = corrected.lowercase()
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
                        islandLabel?.text = CommandAutoCorrect.normalize(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1900L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
        }
        speechRecognizer?.startListening(recognizerIntent)
    }

    private fun executeAutonomousCommand(command: String) {
        execJob?.cancel()
        execJob = scope.launch {
            val maxSteps = if (prefs.autoExecuteEnabled) 12 else 1
            val history = mutableListOf<String>()

            for (step in 0 until maxSteps) {
                val a11y = PangoliAccessibilityService.instance
                if (a11y != null && !a11y.hasActiveElements()) {
                    repeat(5) {
                        delay(400)
                        if (a11y.hasActiveElements()) return@repeat
                    }
                }
                val screenSummary = a11y?.captureScreenSummary() ?: "Accessibility not enabled"
                updateIslandText("Step ${step + 1}...", command)

                val action = PangoliAiClient.planNextAction(
                    providerId = prefs.selectedProviderId,
                    baseUrl = prefs.baseUrl,
                    apiKey = prefs.apiKey,
                    model = prefs.modelName,
                    userCommand = command,
                    screenSummary = screenSummary,
                    stepIndex = step,
                    history = history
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
                    "open_app" -> {
                        val launched = a11y.openApp(action.target)
                        delay(1800)
                        launched
                    }
                    "tap_text" -> a11y.tapByText(action.target)
                    "tap_editable" -> a11y.tapEditable()
                    "tap_xy" -> a11y.tapAt(action.x, action.y)
                    "type_text" -> a11y.typeText(action.text, submit = action.submit)
                    "press_enter" -> a11y.pressEnter()
                    "scroll" -> a11y.scroll(action.target)
                    "back" -> a11y.pressBack()
                    "home" -> a11y.pressHome()
                    "wait" -> {
                        delay(1200)
                        true
                    }
                    else -> false
                }
                history.add("Step $step: ${action.action}(${action.target.ifBlank { action.text }}) -> $ok")
                delay(1000)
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
