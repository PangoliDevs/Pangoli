package com.pangoli.app.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.pangoli.app.MainActivity
import com.pangoli.app.data.PangoliPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket

/**
 * Loopback-only local Model Hub HTTP server (http://127.0.0.1:8767/models).
 * Connected directly to PangoliPrefs so selecting a model checks saved keys,
 * prompts for API key / OAuth when missing, and jumps straight back to the app.
 */
object PangoliModelHub {
    const val HUB_PORT = 8767
    private const val MAX_BODY = 4096
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var running = false

    fun open(context: Context) {
        start(context.applicationContext)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("http://127.0.0.1:$HUB_PORT/models")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun start(context: Context) {
        if (running) return
        val appCtx = context.applicationContext
        val prefs = PangoliPrefs(appCtx)
        running = true

        scope.launch {
            runCatching {
                val ss = ServerSocket(HUB_PORT, 16, InetAddress.getByName("127.0.0.1"))
                while (running) {
                    val client = ss.accept()
                    launch {
                        runCatching {
                            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                            val reqLine = reader.readLine().orEmpty()
                            val parts = reqLine.split(" ")
                            val method = parts.getOrNull(0).orEmpty()
                            val path = parts.getOrNull(1).orEmpty()

                            var contentLen = 0
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (line.isEmpty()) break
                                if (line.lowercase().startsWith("content-length:")) {
                                    contentLen = (line.substringAfter(':').trim().toIntOrNull() ?: 0).coerceIn(0, MAX_BODY)
                                }
                            }
                            val buf = CharArray(contentLen)
                            var read = 0
                            while (read < contentLen) {
                                val r = reader.read(buf, read, contentLen - read)
                                if (r <= 0) break
                                read += r
                            }
                            val bodyStr = String(buf, 0, read)

                            val out = client.getOutputStream()
                            when {
                                method == "GET" && path.startsWith("/models") -> {
                                    val html = runCatching {
                                        appCtx.assets.open("models_hub.html").bufferedReader().use { it.readText() }
                                    }.getOrDefault("<h1>Model Hub missing</h1>").toByteArray(Charsets.UTF_8)
                                    val hdr = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${html.size}\r\nConnection: close\r\n\r\n"
                                    out.write(hdr.toByteArray(Charsets.UTF_8))
                                    out.write(html)
                                }
                                method == "GET" && path.startsWith("/api/models") -> {
                                    val arr = JSONArray()
                                    prefs.getConnectedProviderIds().forEach { arr.put(it) }
                                    val json = JSONObject()
                                        .put("providerId", prefs.selectedProviderId)
                                        .put("model", prefs.modelName)
                                        .put("connectedIds", arr)
                                        .toString()
                                        .toByteArray(Charsets.UTF_8)
                                    val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${json.size}\r\nConnection: close\r\n\r\n"
                                    out.write(hdr.toByteArray(Charsets.UTF_8))
                                    out.write(json)
                                }
                                method == "POST" && path.startsWith("/api/select-model") -> {
                                    val obj = runCatching { JSONObject(bodyStr) }.getOrDefault(JSONObject())
                                    val pid = obj.optString("providerId", "").trim()
                                    val baseUrl = obj.optString("baseUrl", "").trim()
                                    val model = obj.optString("model", "").trim()
                                    val newKey = obj.optString("apiKey", "").trim()
                                    val isLocal = obj.optBoolean("local", false) || pid in setOf("ollama", "lmstudio", "jan", "koboldcpp", "vllm")
                                    val existingKey = newKey.ifBlank { prefs.getProviderKey(pid) }
                                    val safeUrl = baseUrl.startsWith("https://") || baseUrl.startsWith("http://127.0.0.1") || baseUrl.startsWith("http://localhost")

                                    val respObj = when {
                                        pid.isBlank() || model.isBlank() || !safeUrl ->
                                            JSONObject().put("ok", false).put("message", "Invalid provider, model, or URL")
                                        existingKey.isBlank() && !isLocal ->
                                            JSONObject().put("ok", false).put("needsKey", true).put("providerId", pid).put("model", model)
                                        else -> {
                                            prefs.selectedProviderId = pid
                                            prefs.baseUrl = baseUrl
                                            prefs.modelName = model
                                            if (existingKey.isNotBlank()) {
                                                prefs.apiKey = existingKey
                                                prefs.setProviderKey(pid, existingKey)
                                            }
                                            runCatching {
                                                appCtx.startActivity(Intent(appCtx, MainActivity::class.java).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                                })
                                            }
                                            JSONObject().put("ok", true).put("hasKey", true).put("returnUrl", "pangoli://models-done")
                                        }
                                    }
                                    val bytes = respObj.toString().toByteArray(Charsets.UTF_8)
                                    val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                                    out.write(hdr.toByteArray(Charsets.UTF_8))
                                    out.write(bytes)
                                }
                                else -> {
                                    out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                                }
                            }
                            out.flush()
                            client.close()
                        }
                    }
                }
            }.onFailure { running = false }
        }
    }
}
