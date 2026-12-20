package com.pangoli.app.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class AgentAction(
    val action: String,
    val target: String = "",
    val text: String = "",
    val x: Int = 0,
    val y: Int = 0,
    val submit: Boolean = true,
    val say: String = ""
)

object PangoliAiClient {

    suspend fun testConnection(
        providerId: String,
        baseUrl: String,
        apiKey: String,
        model: String
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trimEnd('/')
            if (providerId == "anthropic") {
                val url = URL("$cleanBase/messages")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12000
                    readTimeout = 12000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-api-key", apiKey)
                    setRequestProperty("anthropic-version", "2023-06-01")
                }
                val body = JSONObject().apply {
                    put("model", model)
                    put("max_tokens", 16)
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", "Reply with OK")
                    }))
                }
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                val code = conn.responseCode
                if (code in 200..299) {
                    true to "Connected to Anthropic ($model)."
                } else {
                    val err = readStream(conn.errorStream)
                    false to "HTTP $code: ${extractApiError(err)}"
                }
            } else {
                val url = URL("$cleanBase/chat/completions")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12000
                    readTimeout = 12000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    if (apiKey.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer $apiKey")
                    }
                }
                val body = JSONObject().apply {
                    put("model", model)
                    put("max_tokens", 16)
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", "Reply with OK")
                    }))
                }
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                val code = conn.responseCode
                if (code in 200..299) {
                    true to "Connected to $model."
                } else {
                    val err = readStream(conn.errorStream)
                    false to "HTTP $code: ${extractApiError(err)}"
                }
            }
        }.getOrElse { e ->
            false to (e.message ?: "Connection failed")
        }
    }

    suspend fun planNextAction(
        providerId: String,
        baseUrl: String,
        apiKey: String,
        model: String,
        userCommand: String,
        screenSummary: String,
        stepIndex: Int,
        history: List<String> = emptyList()
    ): AgentAction = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() && providerId != "ollama") {
            return@withContext localFallbackAction(userCommand, screenSummary, stepIndex)
        }

        val systemPrompt = """
            You are Pangoli, a step-by-step autonomous Android phone assistant.
            The user command comes from voice recognition; auto-correct obvious typos.
            IMPORTANT RULES:
            1) If the user asks to message/call/search someone WITHOUT specifying which app (e.g. "message Salman how is he doing"), return {"action":"ask","say":"Which app? WhatsApp or Instagram?"} BEFORE opening anything.
            2) Execute strictly ONE small step at a time based on the current screen elements and previous steps:
               - First: open_app
               - Second: tap_text("Search") or tap the search tab/icon
               - Third: tap_editable if an [edit] box is not yet focused
               - Fourth: type_text with "submit":true
               - Fifth: tap the matching contact/profile/result, then tap message box, then type_text with "submit":true.
            3) Never repeat a failed step blindly; if a screen is still loading, return {"action":"wait","say":"Loading..."}.
            Allowed JSON actions (return ONLY one JSON object, no markdown):
            - {"action":"ask","say":"Which app? WhatsApp or Instagram?"}
            - {"action":"open_app","target":"Instagram","say":"Opening Instagram"}
            - {"action":"tap_text","target":"Search","say":"Opening search"}
            - {"action":"tap_editable","say":"Focusing input"}
            - {"action":"tap_xy","x":360,"y":800,"say":"Tapping"}
            - {"action":"type_text","text":"bmw","submit":true,"say":"Typing bmw"}
            - {"action":"press_enter","say":"Submitting"}
            - {"action":"scroll","target":"down","say":"Scrolling"}
            - {"action":"back","say":"Going back"}
            - {"action":"home","say":"Going home"}
            - {"action":"wait","say":"Waiting for screen"}
            - {"action":"done","say":"Done"}
        """.trimIndent()

        val historyText = if (history.isEmpty()) "None" else history.joinToString("\n")
        val userPrompt = """
            Step: $stepIndex
            User command: $userCommand
            Previous steps:
            $historyText
            Current screen elements:
            $screenSummary
        """.trimIndent()

        runCatching {
            val cleanBase = baseUrl.trimEnd('/')
            val rawReply = if (providerId == "anthropic") {
                val url = URL("$cleanBase/messages")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 20000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-api-key", apiKey)
                    setRequestProperty("anthropic-version", "2023-06-01")
                }
                val body = JSONObject().apply {
                    put("model", model)
                    put("max_tokens", 240)
                    put("system", systemPrompt)
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", userPrompt)
                    }))
                }
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val err = extractApiError(readStream(conn.errorStream))
                    return@runCatching AgentAction("done", say = "Provider error ($code): $err")
                }
                val json = JSONObject(readStream(conn.inputStream))
                json.getJSONArray("content").getJSONObject(0).getString("text")
            } else {
                val url = URL("$cleanBase/chat/completions")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 20000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    if (apiKey.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer $apiKey")
                    }
                }
                val body = JSONObject().apply {
                    put("model", model)
                    put("max_tokens", 240)
                    put("messages", JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                        put(JSONObject().put("role", "user").put("content", userPrompt))
                    })
                }
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val err = extractApiError(readStream(conn.errorStream))
                    return@runCatching AgentAction("done", say = "Model error ($code): $err")
                }
                val json = JSONObject(readStream(conn.inputStream))
                json.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
            }

            parseActionJson(rawReply)
        }.getOrElse { e ->
            AgentAction(action = "done", say = "AI error: ${e.message?.take(60) ?: "unknown"}")
        }
    }

    private fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
        if (!has(key) || isNull(key)) return fallback
        val value = optString(key, fallback).trim()
        return if (value.equals("null", ignoreCase = true) || value.equals("undefined", ignoreCase = true)) {
            fallback
        } else {
            value
        }
    }

    private fun parseActionJson(raw: String): AgentAction {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) {
            return AgentAction(action = "done", say = raw.take(80))
        }
        val obj = JSONObject(raw.substring(start, end + 1))
        val action = obj.optCleanString("action", "done")
        val target = obj.optCleanString("target", "")
        var text = obj.optCleanString("text", "")
        if (action == "type_text" && text.isBlank() && target.isNotBlank()) {
            text = target
        }
        return AgentAction(
            action = action,
            target = target,
            text = text,
            x = obj.optInt("x", 0),
            y = obj.optInt("y", 0),
            submit = obj.optBoolean("submit", true),
            say = obj.optCleanString("say", "")
        )
    }

    private fun localFallbackAction(command: String, screenSummary: String, stepIndex: Int): AgentAction {
        val lower = command.lowercase().trim()
        val hasApp = listOf("whatsapp", "instagram", "youtube", "tiktok", "messages", "telegram")
            .firstOrNull { lower.contains(it) }

        // 1) "message <person> <text>" without an app -> ask where!
        val msgMatch = Regex("^(?:message|send\\s+message\\s+to|text)\\s+([a-z0-9_]+)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(command)
        if (msgMatch != null) {
            val person = msgMatch.groupValues[1].trim()
            val body = msgMatch.groupValues[2].replace(Regex("\\b(?:on|in|using)\\s+(whatsapp|instagram|messages|telegram)\\b", RegexOption.IGNORE_CASE), "").trim()
            if (hasApp == null) {
                return AgentAction("ask", say = "Where should I message $person? WhatsApp or Instagram?")
            }
            return when (stepIndex) {
                0 -> AgentAction("open_app", target = hasApp, say = "Opening $hasApp")
                1 -> AgentAction("tap_text", target = "search", say = "Opening search")
                2 -> AgentAction("tap_editable", say = "Focusing search bar")
                3 -> AgentAction("type_text", text = person, submit = true, say = "Searching $person")
                4 -> AgentAction("tap_text", target = person, say = "Opening $person")
                5 -> AgentAction("tap_editable", say = "Tapping message bar")
                6 -> AgentAction("type_text", text = body, submit = true, say = "Sending message")
                7 -> AgentAction("tap_text", target = "send", say = "Sending")
                else -> AgentAction("done", say = "Messaged $person on $hasApp")
            }
        }

        // 2) "open <app> and search [for] [example] <query>" -> state-aware step-by-step
        val openAndSearch = Regex("^open\\s+([a-z0-9\\s]+?)\\s+(?:and\\s+)?search\\s+(?:for\\s+example\\s+|for\\s+)?(.+)$", RegexOption.IGNORE_CASE)
            .find(command)
        if (openAndSearch != null) {
            val app = openAndSearch.groupValues[1].trim()
            val query = openAndSearch.groupValues[2]
                .replace(Regex("^(?:for\\s+example|example)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            val hasEditBox = screenSummary.contains("[edit")
            val alreadyTyped = screenSummary.contains("\"$query\"", ignoreCase = true)
            val hasProfilePrompt = screenSummary.contains("use without an account", ignoreCase = true) ||
                screenSummary.contains("choose an account", ignoreCase = true) ||
                screenSummary.contains("continue as", ignoreCase = true)
            return when {
                stepIndex == 0 -> AgentAction("open_app", target = app, say = "Opening $app")
                hasProfilePrompt && screenSummary.contains("continue as", ignoreCase = true) ->
                    AgentAction("tap_text", target = "continue as", say = "Picking profile")
                hasProfilePrompt && screenSummary.contains("use without an account", ignoreCase = true) ->
                    AgentAction("tap_text", target = "use without an account", say = "Entering Chrome")
                alreadyTyped -> AgentAction("press_enter", say = "Submitting $query")
                !hasEditBox -> AgentAction("tap_text", target = "search", say = "Moving to search")
                stepIndex <= 5 -> AgentAction("type_text", text = query, submit = true, say = "Searching $query")
                else -> AgentAction("done", say = "Searched $query in $app")
            }
        }

        if (stepIndex > 0) {
            return AgentAction("done", say = "Step complete")
        }
        return when {
            lower.startsWith("open ") -> {
                val app = command.substring(5).trim()
                AgentAction("open_app", target = app, say = "Opening $app")
            }
            lower.startsWith("search ") -> {
                val q = command.substring(7).removePrefix("for ").trim()
                AgentAction("type_text", text = q, submit = true, say = "Searching $q")
            }
            lower.contains("go home") || lower == "home" ->
                AgentAction("home", say = "Going home")
            lower.contains("go back") || lower == "back" ->
                AgentAction("back", say = "Going back")
            lower.contains("scroll down") ->
                AgentAction("scroll", target = "down", say = "Scrolling down")
            lower.contains("scroll up") ->
                AgentAction("scroll", target = "up", say = "Scrolling up")
            lower.startsWith("tap ") -> {
                val target = command.substring(4).trim()
                AgentAction("tap_text", target = target, say = "Tapping $target")
            }
            else -> AgentAction(
                "done",
                say = "Connect a free AI key in Connect for: $command"
            )
        }
    }

    private fun extractApiError(raw: String): String {
        if (raw.isBlank()) return "Request rejected"
        return runCatching {
            val obj = JSONObject(raw)
            obj.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: raw.take(120)
        }.getOrElse { raw.take(120) }
    }

    private fun readStream(stream: java.io.InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream)).use { it.readText() }
    }
}
