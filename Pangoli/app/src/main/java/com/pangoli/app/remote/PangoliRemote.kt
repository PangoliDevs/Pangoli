package com.pangoli.app.remote

import android.content.Context
import com.pangoli.app.data.PangoliPrefs
import com.pangoli.app.service.DynamicIslandService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

object PangoliRemote {
    const val PHONE_PORT = 8765
    const val PC_PORT = 8766
    private const val MAX_BODY_BYTES = 4096

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val failedAttempts = ConcurrentHashMap<String, MutableList<Long>>()

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    fun getLocalIpAddress(): String {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()
                ?.flatMap { it.inetAddresses.toList() }
                ?.firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress ?: "Not on Wi-Fi"
        }.getOrDefault("Unavailable")
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }

    private fun isRateLimited(ip: String): Boolean {
        val now = System.currentTimeMillis()
        val hits = failedAttempts.getOrPut(ip) { mutableListOf() }
        synchronized(hits) {
            hits.removeAll { now - it > 60_000L }
            return hits.size >= 5
        }
    }

    private fun recordFailure(ip: String) {
        val now = System.currentTimeMillis()
        val hits = failedAttempts.getOrPut(ip) { mutableListOf() }
        synchronized(hits) {
            hits.removeAll { now - it > 60_000L }
            hits.add(now)
        }
    }

    fun startServer(context: Context) {
        if (isRunning) return
        val appCtx = context.applicationContext
        val prefs = PangoliPrefs(appCtx)
        isRunning = true

        scope.launch {
            runCatching {
                val ss = ServerSocket(PHONE_PORT)
                serverSocket = ss
                while (isRunning) {
                    val client = ss.accept()
                    launch {
                        runCatching {
                            val clientIp = client.inetAddress?.hostAddress ?: "unknown"
                            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                            val requestLine = reader.readLine().orEmpty()
                            val headers = mutableMapOf<String, String>()
                            var contentLength = 0
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (line.isEmpty()) break
                                val idx = line.indexOf(':')
                                if (idx > 0) {
                                    val k = line.substring(0, idx).trim().lowercase()
                                    val v = line.substring(idx + 1).trim()
                                    headers[k] = v
                                    if (k == "content-length") {
                                        contentLength = (v.toIntOrNull() ?: 0).coerceIn(0, MAX_BODY_BYTES)
                                    }
                                }
                            }
                            val bodyChars = CharArray(contentLength)
                            var readTotal = 0
                            while (readTotal < contentLength) {
                                val r = reader.read(bodyChars, readTotal, contentLength - readTotal)
                                if (r <= 0) break
                                readTotal += r
                            }
                            val body = String(bodyChars, 0, readTotal)
                            val pin = headers["x-pangoli-pin"].orEmpty()

                            val responseJson: String
                            val statusLine: String
                            if (requestLine.startsWith("GET /ping")) {
                                statusLine = "HTTP/1.1 200 OK"
                                responseJson = """{"ok":true,"device":"android","app":"Pangoli"}"""
                            } else if (isRateLimited(clientIp)) {
                                statusLine = "HTTP/1.1 429 Too Many Requests"
                                responseJson = """{"ok":false,"error":"Too many attempts"}"""
                            } else if (!constantTimeEquals(pin, prefs.remotePin)) {
                                recordFailure(clientIp)
                                statusLine = "HTTP/1.1 403 Forbidden"
                                responseJson = """{"ok":false,"error":"Invalid PIN"}"""
                            } else if (requestLine.startsWith("POST /command")) {
                                val cmd = JSONObject(body).optString("command", "").trim().take(500)
                                if (cmd.isNotEmpty()) {
                                    DynamicIslandService.runCommand(appCtx, cmd)
                                    statusLine = "HTTP/1.1 200 OK"
                                    responseJson = JSONObject().put("ok", true).put("queued", cmd).toString()
                                } else {
                                    statusLine = "HTTP/1.1 400 Bad Request"
                                    responseJson = """{"ok":false,"error":"Empty command"}"""
                                }
                            } else {
                                statusLine = "HTTP/1.1 404 Not Found"
                                responseJson = """{"ok":false}"""
                            }

                            val out = OutputStreamWriter(client.getOutputStream())
                            val bytes = responseJson.toByteArray()
                            out.write("$statusLine\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n$responseJson")
                            out.flush()
                            client.close()
                        }
                    }
                }
            }
            isRunning = false
        }
    }

    fun stopServer() {
        isRunning = false
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    suspend fun sendToPc(host: String, pin: String, command: String): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").substringBefore(":")
                val url = URL("http://$cleanHost:$PC_PORT/command")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 5000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("X-Pangoli-Pin", pin.trim())
                }
                val payload = JSONObject().put("command", command.take(500)).toString()
                OutputStreamWriter(conn.outputStream).use { it.write(payload) }
                val code = conn.responseCode
                if (code in 200..299) {
                    true to "Sent to PC ($cleanHost)"
                } else {
                    false to "PC rejected ($code)"
                }
            }.getOrElse { e ->
                false to (e.message ?: "PC unreachable")
            }
        }
}
