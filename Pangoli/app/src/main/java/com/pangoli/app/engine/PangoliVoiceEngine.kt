package com.pangoli.app.engine

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.pangoli.app.data.PangoliPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class PangoliVoiceEngine(
    private val context: Context,
    private val prefs: PangoliPrefs
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context, this)
    private var ttsReady = false
    private var mediaPlayer: MediaPlayer? = null
    private var pendingDoneCallback: (() -> Unit)? = null

    @Volatile
    var isSpeaking: Boolean = false
        private set

    fun stopSpeaking() {
        isSpeaking = false
        pendingDoneCallback = null
        runCatching { tts?.stop() }
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
            mediaPlayer = null
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            ttsReady = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    isSpeaking = true
                }
                override fun onDone(utteranceId: String?) {
                    isSpeaking = false
                    val cb = pendingDoneCallback
                    pendingDoneCallback = null
                    cb?.invoke()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    isSpeaking = false
                    val cb = pendingDoneCallback
                    pendingDoneCallback = null
                    cb?.invoke()
                }
            })
        }
    }

    suspend fun speak(text: String, onFinished: () -> Unit) {
        if (!prefs.voiceFeedbackEnabled || text.isBlank()) {
            onFinished()
            return
        }

        val engine = prefs.voiceEngine
        if (engine == "elevenlabs" && prefs.elevenLabsApiKey.isNotBlank()) {
            val played = playElevenLabs(text, onFinished)
            if (played) return
        }

        // Open-source / Neural-tuned local TTS fallback (never goes silent)
        withContext(Dispatchers.Main) {
            if (!ttsReady) {
                onFinished()
                return@withContext
            }
            val voiceHint = prefs.openSourceVoiceName
            val pitch = when {
                voiceHint.contains("Guy") -> 0.88f
                voiceHint.contains("Sonia") -> 1.06f
                voiceHint.contains("Jenny") -> 1.02f
                else -> 1.0f
            }
            tts?.setPitch(pitch)
            tts?.setSpeechRate(1.03f)
            isSpeaking = true
            pendingDoneCallback = onFinished
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pangoli_${System.currentTimeMillis()}")
        }
    }

    private suspend fun playElevenLabs(text: String, onFinished: () -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val voiceId = prefs.elevenLabsVoiceId
                val url = URL("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 12000
                    doOutput = true
                    setRequestProperty("xi-api-key", prefs.elevenLabsApiKey)
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "audio/mpeg")
                }
                val body = JSONObject().apply {
                    put("text", text)
                    put("model_id", "eleven_turbo_v2_5")
                }
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                if (conn.responseCode !in 200..299) return@runCatching false

                val tempMp3 = File(context.cacheDir, "pangoli_tts.mp3")
                conn.inputStream.use { input ->
                    FileOutputStream(tempMp3).use { output ->
                        input.copyTo(output)
                    }
                }
                withContext(Dispatchers.Main) {
                    mediaPlayer?.release()
                    mediaPlayer = MediaPlayer().apply {
                        setDataSource(tempMp3.absolutePath)
                        setOnCompletionListener {
                            isSpeaking = false
                            onFinished()
                        }
                        setOnErrorListener { _, _, _ ->
                            isSpeaking = false
                            onFinished()
                            true
                        }
                        prepare()
                        isSpeaking = true
                        start()
                    }
                }
                true
            }.getOrDefault(false)
        }

    fun release() {
        mediaPlayer?.release()
        mediaPlayer = null
        tts?.shutdown()
        tts = null
    }
}
