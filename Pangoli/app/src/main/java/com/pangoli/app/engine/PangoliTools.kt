package com.pangoli.app.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.media.ImageReader
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import androidx.core.content.ContextCompat
import com.pangoli.app.data.PangoliPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume

object PangoliTools {

    fun diagnoseNetwork(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return "No active internet connection detected."
        val caps = cm.getNetworkCapabilities(net) ?: return "Network capabilities unavailable."
        val downKbps = caps.linkDownstreamBandwidthKbps
        val upKbps = caps.linkUpstreamBandwidthKbps
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            else -> "Network"
        }
        val downMbps = downKbps / 1000
        val upMbps = upKbps / 1000
        return if (downMbps < 5) {
            "$type feels slow (${downMbps} Mbps down / ${upMbps} Mbps up). Try toggling Airplane mode or switching Wi-Fi bands."
        } else {
            "$type looks healthy (${downMbps} Mbps down / ${upMbps} Mbps up)."
        }
    }

    suspend fun searchGithubSkill(query: String): Triple<String, String, Int>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = query.replace(Regex("[^a-zA-Z0-9\\s\\-]"), "").trim()
                val encoded = URLEncoder.encode("$clean skill template", "UTF-8")
                val url = URL("https://api.github.com/search/repositories?q=$encoded&sort=stars&per_page=1")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("User-Agent", "Pangoli-Android/1.0")
                    setRequestProperty("Accept", "application/vnd.github+json")
                }
                if (conn.responseCode !in 200..299) return@runCatching null
                val raw = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val items = JSONObject(raw).optJSONArray("items") ?: return@runCatching null
                if (items.length() == 0) return@runCatching null
                val repo = items.getJSONObject(0)
                val htmlUrl = repo.optString("html_url", "")
                if (!htmlUrl.startsWith("https://github.com/")) return@runCatching null
                Triple(repo.optString("full_name", ""), htmlUrl, repo.optInt("stargazers_count", 0))
            }.getOrNull()
        }

    suspend fun captureFrontCameraAndAnalyze(
        context: Context,
        prefs: PangoliPrefs,
        question: String
    ): String {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return "Please grant Camera permission first so I can look."
        }
        val b64 = captureSingleFrontJpegB64(context)
            ?: return "Could not access the front camera right now."

        val apiKey = prefs.apiKey
        val base = prefs.baseUrl.trimEnd('/')
        if (apiKey.isBlank() && prefs.selectedProviderId != "ollama") {
            return "Captured photo. Add a free Gemini or Groq key in Connect to identify it."
        }
        if (!base.startsWith("https://") && !base.startsWith("http://127.0.0.1")) {
            return "Blocked insecure HTTP AI endpoint. Use HTTPS."
        }
        val model = if (prefs.selectedProviderId == "groq" && !prefs.modelName.contains("llama-4")) {
            "meta-llama/llama-4-scout-17b-16e-instruct"
        } else {
            prefs.modelName
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("$base/chat/completions")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 20000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer $apiKey")
                }
                val content = JSONArray()
                    .put(
                        JSONObject().put("type", "text").put(
                            "text",
                            "Answer in 1-2 short sentences for voice playback. Estimate calories if food is shown. Question: $question"
                        )
                    )
                    .put(
                        JSONObject().put("type", "image_url").put(
                            "image_url",
                            JSONObject().put("url", "data:image/jpeg;base64,$b64")
                        )
                    )
                val body = JSONObject()
                    .put("model", model)
                    .put("max_tokens", 130)
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                val raw = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                JSONObject(raw).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content").trim()
            }.getOrElse { e ->
                "Camera vision error: ${e.message?.take(60) ?: "unknown"}"
            }
        }
    }

    @Suppress("MissingPermission")
    private suspend fun captureSingleFrontJpegB64(context: Context): String? =
        suspendCancellableCoroutine { cont ->
            val thread = HandlerThread("pangoli_cam").apply { start() }
            val handler = Handler(thread.looper)
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            var resumed = false

            fun finish(value: String?, dev: CameraDevice? = null, reader: ImageReader? = null) {
                if (resumed) return
                resumed = true
                runCatching { dev?.close() }
                runCatching { reader?.close() }
                runCatching { thread.quitSafely() }
                cont.resume(value)
            }

            runCatching {
                val camId = cm.cameraIdList.firstOrNull { id ->
                    cm.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
                } ?: cm.cameraIdList.firstOrNull()
                if (camId == null) {
                    finish(null)
                    return@suspendCancellableCoroutine
                }

                val reader = ImageReader.newInstance(640, 480, ImageFormat.JPEG, 2)
                var openedDevice: CameraDevice? = null
                reader.setOnImageAvailableListener({ r ->
                    val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                    val buf = img.planes[0].buffer
                    val bytes = ByteArray(buf.remaining())
                    buf.get(bytes)
                    img.close()
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    finish(b64, openedDevice, reader)
                }, handler)

                cm.openCamera(camId, object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        openedDevice = camera
                        runCatching {
                            @Suppress("DEPRECATION")
                            camera.createCaptureSession(
                                listOf(reader.surface),
                                object : CameraCaptureSession.StateCallback() {
                                    override fun onConfigured(session: CameraCaptureSession) {
                                        runCatching {
                                            val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                                            req.addTarget(reader.surface)
                                            session.capture(req.build(), null, handler)
                                        }.onFailure { finish(null, camera, reader) }
                                    }

                                    override fun onConfigureFailed(session: CameraCaptureSession) {
                                        finish(null, camera, reader)
                                    }
                                },
                                handler
                            )
                        }.onFailure { finish(null, camera, reader) }
                    }

                    override fun onDisconnected(camera: CameraDevice) = finish(null, camera, reader)
                    override fun onError(camera: CameraDevice, error: Int) = finish(null, camera, reader)
                }, handler)

                handler.postDelayed({ finish(null, openedDevice, reader) }, 4500L)
            }.onFailure { finish(null) }
        }
}
