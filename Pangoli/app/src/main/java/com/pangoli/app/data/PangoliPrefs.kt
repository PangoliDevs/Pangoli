package com.pangoli.app.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class AiProviderPreset(
    val id: String,
    val name: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val recommendedModels: List<String>,
    val authHint: String
)

data class ThemeAccentOption(
    val id: String,
    val name: String,
    val hex: Long,
    val darkTextOnAccent: Boolean
)

data class ElevenLabsVoice(
    val id: String,
    val name: String,
    val style: String
)

data class PangoliShortcut(
    val id: String,
    val title: String,
    val command: String
)

object ThemeAccents {
    val options = listOf(
        ThemeAccentOption("yellow", "Electric Yellow", 0xFFFFD400, true),
        ThemeAccentOption("nightsky", "Night Sky White", 0xFFFFFFFF, true),
        ThemeAccentOption("emerald", "Neon Emerald", 0xFF22C55E, true),
        ThemeAccentOption("cyan", "Ice Cyan", 0xFF06B6D4, true),
        ThemeAccentOption("orange", "Solar Orange", 0xFFF97316, true),
        ThemeAccentOption("crimson", "Crimson Red", 0xFFEF4444, false),
        ThemeAccentOption("violet", "Royal Violet", 0xFFA855F7, false),
        ThemeAccentOption("mono", "Pure White", 0xFFFFFFFF, true)
    )

    fun byId(id: String): ThemeAccentOption =
        options.firstOrNull { it.id == id } ?: options.first()
}

object VoicePresets {
    val elevenLabsVoices = listOf(
        ElevenLabsVoice("21m00Tcm4TlvDq8ikWAM", "Rachel", "Warm & clear"),
        ElevenLabsVoice("pNInz6obpgDQGcFmaJgB", "Adam", "Deep & confident"),
        ElevenLabsVoice("EXAVITQu4vr4xnSDxMaL", "Bella", "Soft conversational"),
        ElevenLabsVoice("ErXwobaYiN019PkySvjV", "Antoni", "Expressive"),
        ElevenLabsVoice("TxGEqnHWrfWFTfGW9XjX", "Josh", "Natural young")
    )

    val openSourceVoices = listOf(
        "en-US-AriaNeural" to "Aria (Open Neural US)",
        "en-US-GuyNeural" to "Guy (Open Neural US)",
        "en-GB-SoniaNeural" to "Sonia (Open Neural UK)",
        "en-US-JennyNeural" to "Jenny (Conversational)"
    )
}

object AiProviders {
    val presets = listOf(
        AiProviderPreset(
            id = "groq",
            name = "Groq (Free Tier)",
            defaultBaseUrl = "https://api.groq.com/openai/v1",
            defaultModel = "llama-3.3-70b-versatile",
            recommendedModels = listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant", "gemma2-9b-it", "mixtral-8x7b-32768"),
            authHint = "gsk_..."
        ),
        AiProviderPreset(
            id = "gemini",
            name = "Google Gemini (Free Tier)",
            defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
            defaultModel = "gemini-2.0-flash",
            recommendedModels = listOf("gemini-2.0-flash", "gemini-2.0-flash-lite", "gemini-1.5-flash"),
            authHint = "AIza..."
        ),
        AiProviderPreset(
            id = "openrouter",
            name = "OpenRouter (Free Models)",
            defaultBaseUrl = "https://openrouter.ai/api/v1",
            defaultModel = "google/gemini-2.0-flash-exp:free",
            recommendedModels = listOf(
                "google/gemini-2.0-flash-exp:free",
                "meta-llama/llama-3.3-70b-instruct:free",
                "deepseek/deepseek-chat-v3-0324:free",
                "qwen/qwen-2.5-72b-instruct:free"
            ),
            authHint = "sk-or-..."
        ),
        AiProviderPreset(
            id = "together",
            name = "Together AI (Free Models)",
            defaultBaseUrl = "https://api.together.xyz/v1",
            defaultModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo-Free",
            recommendedModels = listOf(
                "meta-llama/Llama-3.3-70B-Instruct-Turbo-Free",
                "deepseek-ai/DeepSeek-R1-Distill-Llama-70B-free"
            ),
            authHint = "Bearer token"
        ),
        AiProviderPreset(
            id = "mistral",
            name = "Mistral AI (Free Tier)",
            defaultBaseUrl = "https://api.mistral.ai/v1",
            defaultModel = "mistral-small-latest",
            recommendedModels = listOf("mistral-small-latest", "open-mistral-nemo", "codestral-latest"),
            authHint = "api key"
        ),
        AiProviderPreset("cerebras", "Cerebras (Free Tier)", "https://api.cerebras.ai/v1", "llama3.3-70b", listOf("llama3.3-70b", "llama3.1-8b"), "csk-..."),
        AiProviderPreset("sambanova", "SambaNova Cloud (Free Tier)", "https://api.sambanova.ai/v1", "Meta-Llama-3.3-70B-Instruct", listOf("Meta-Llama-3.3-70B-Instruct", "DeepSeek-R1"), "api key"),
        AiProviderPreset("github", "GitHub Models (Free Tier)", "https://models.inference.ai.azure.com", "gpt-4o-mini", listOf("gpt-4o-mini", "Meta-Llama-3.1-70B-Instruct"), "ghp_..."),
        AiProviderPreset("huggingface", "Hugging Face Router (Free)", "https://router.huggingface.co/v1", "meta-llama/Llama-3.2-3B-Instruct", listOf("meta-llama/Llama-3.2-3B-Instruct", "Qwen/Qwen2.5-72B-Instruct"), "hf_..."),
        AiProviderPreset("cohere", "Cohere (Free Trial)", "https://api.cohere.com/compatibility/v1", "command-r-plus", listOf("command-r-plus", "command-r"), "api key"),
        AiProviderPreset("cloudflare", "Cloudflare Workers AI (Free)", "https://api.cloudflare.com/client/v4/accounts/ACCOUNT_ID/ai/v1", "@cf/meta/llama-3.1-8b-instruct", listOf("@cf/meta/llama-3.1-8b-instruct"), "token"),
        AiProviderPreset("fireworks", "Fireworks AI (Free Credit)", "https://api.fireworks.ai/inference/v1", "accounts/fireworks/models/llama-v3p3-70b-instruct", listOf("accounts/fireworks/models/llama-v3p3-70b-instruct"), "fw_..."),
        AiProviderPreset("deepinfra", "DeepInfra (Free Tier)", "https://api.deepinfra.com/v1/openai", "meta-llama/Llama-3.3-70B-Instruct", listOf("meta-llama/Llama-3.3-70B-Instruct"), "token"),
        AiProviderPreset("siliconflow", "SiliconFlow (Free Tier)", "https://api.siliconflow.cn/v1", "Qwen/Qwen2.5-7B-Instruct", listOf("Qwen/Qwen2.5-7B-Instruct", "deepseek-ai/DeepSeek-V3"), "sk-..."),
        AiProviderPreset("nvidia", "NVIDIA NIM (Free Credits)", "https://integrate.api.nvidia.com/v1", "meta/llama-3.3-70b-instruct", listOf("meta/llama-3.3-70b-instruct"), "nvapi-..."),
        AiProviderPreset("novita", "Novita AI (Free Credit)", "https://api.novita.ai/v3/openai", "meta-llama/llama-3.3-70b-instruct", listOf("meta-llama/llama-3.3-70b-instruct"), "api key"),
        AiProviderPreset("chutes", "Chutes AI (Free Tier)", "https://llm.chutes.ai/v1", "deepseek-ai/DeepSeek-V3-0324", listOf("deepseek-ai/DeepSeek-V3-0324"), "cpk_..."),
        AiProviderPreset("hyperbolic", "Hyperbolic (Free Credit)", "https://api.hyperbolic.xyz/v1", "meta-llama/Llama-3.3-70B-Instruct", listOf("meta-llama/Llama-3.3-70B-Instruct"), "api key"),
        AiProviderPreset("glhf", "GLHF.chat (Free Open Models)", "https://glhf.chat/api/openai/v1", "hf:meta-llama/Llama-3.3-70B-Instruct", listOf("hf:meta-llama/Llama-3.3-70B-Instruct"), "glhf_..."),
        AiProviderPreset("nebius", "Nebius AI Studio (Free Credit)", "https://api.studio.nebius.ai/v1", "meta-llama/Llama-3.3-70B-Instruct", listOf("meta-llama/Llama-3.3-70B-Instruct"), "api key"),
        AiProviderPreset("scaleway", "Scaleway GenAI (Free Tier)", "https://api.scaleway.ai/v1", "llama-3.1-70b-instruct", listOf("llama-3.1-70b-instruct"), "api key"),
        AiProviderPreset("ovh", "OVHcloud AI Endpoints (Free)", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1", "Meta-Llama-3_3-70B-Instruct", listOf("Meta-Llama-3_3-70B-Instruct"), "token"),
        AiProviderPreset("kluster", "Kluster AI (Free Credit)", "https://api.kluster.ai/v1", "klusterai/Meta-Llama-3.3-70B-Instruct-Turbo", listOf("klusterai/Meta-Llama-3.3-70B-Instruct-Turbo"), "api key"),
        AiProviderPreset("featherless", "Featherless AI", "https://api.featherless.ai/v1", "meta-llama/Meta-Llama-3.1-8B-Instruct", listOf("meta-llama/Meta-Llama-3.1-8B-Instruct"), "api key"),
        AiProviderPreset("xai", "xAI Grok", "https://api.x.ai/v1", "grok-2-latest", listOf("grok-2-latest"), "xai-..."),
        AiProviderPreset("lmstudio", "LM Studio (Free Local)", "http://127.0.0.1:1234/v1", "local-model", listOf("local-model"), "local"),
        AiProviderPreset("jan", "Jan AI (Free Local)", "http://127.0.0.1:1337/v1", "llama3.2", listOf("llama3.2"), "local"),
        AiProviderPreset("koboldcpp", "KoboldCpp (Free Local)", "http://127.0.0.1:5001/v1", "default", listOf("default"), "local"),
        AiProviderPreset("vllm", "vLLM (Free Local Server)", "http://127.0.0.1:8000/v1", "default", listOf("default"), "local"),
        AiProviderPreset(
            id = "ollama",
            name = "Ollama (100% Free Local)",
            defaultBaseUrl = "http://127.0.0.1:11434/v1",
            defaultModel = "llama3.2",
            recommendedModels = listOf("llama3.2", "qwen2.5:7b", "mistral"),
            authHint = "ollama"
        ),
        AiProviderPreset(
            id = "deepseek",
            name = "DeepSeek",
            defaultBaseUrl = "https://api.deepseek.com/v1",
            defaultModel = "deepseek-chat",
            recommendedModels = listOf("deepseek-chat", "deepseek-reasoner"),
            authHint = "sk-..."
        ),
        AiProviderPreset(
            id = "custom",
            name = "Custom Free / OpenAI-Compatible",
            defaultBaseUrl = "https://api.example.com/v1",
            defaultModel = "llama-3.3-70b-versatile",
            recommendedModels = listOf("llama-3.3-70b-versatile", "gemini-2.0-flash"),
            authHint = "Bearer token"
        )
    )

    fun byId(id: String): AiProviderPreset =
        presets.firstOrNull { it.id == id } ?: presets.first()
}

class PangoliPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("pangoli_prefs", Context.MODE_PRIVATE)

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean("onboarding_completed", false)
        set(value) = prefs.edit().putBoolean("onboarding_completed", value).apply()

    var darkMode: Boolean
        get() = prefs.getBoolean("dark_mode", true)
        set(value) = prefs.edit().putBoolean("dark_mode", value).apply()

    // Separate theme selector: "dark" (obsidian black) | "nightsky" (night sky blue + white) | "light"
    var themeMode: String
        get() = prefs.getString("theme_mode", if (darkMode) "dark" else "light") ?: "dark"
        set(value) {
            prefs.edit()
                .putString("theme_mode", value)
                .putBoolean("dark_mode", value != "light")
                .apply()
        }

    var accentColorId: String
        get() = prefs.getString("accent_color_id", "yellow") ?: "yellow"
        set(value) = prefs.edit().putString("accent_color_id", value).apply()

    var selectedProviderId: String
        get() = prefs.getString("provider_id", "groq") ?: "groq"
        set(value) = prefs.edit().putString("provider_id", value).apply()

    var baseUrl: String
        get() = prefs.getString("base_url", AiProviders.byId(selectedProviderId).defaultBaseUrl)
            ?: AiProviders.byId(selectedProviderId).defaultBaseUrl
        set(value) = prefs.edit().putString("base_url", value.trim()).apply()

    var apiKey: String
        get() = prefs.getString("api_key", "") ?: ""
        set(value) {
            val clean = value.trim()
            prefs.edit().putString("api_key", clean).apply()
            if (clean.isNotEmpty()) {
                setProviderKey(selectedProviderId, clean)
            }
        }

    fun getProviderKey(providerId: String): String {
        val mapRaw = prefs.getString("provider_keys_json", null) ?: return if (selectedProviderId == providerId) apiKey else ""
        return runCatching {
            val obj = JSONObject(mapRaw)
            obj.optString(providerId, "").ifBlank { if (selectedProviderId == providerId) apiKey else "" }
        }.getOrDefault(if (selectedProviderId == providerId) apiKey else "")
    }

    fun setProviderKey(providerId: String, key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        val obj = runCatching {
            JSONObject(prefs.getString("provider_keys_json", "{}") ?: "{}")
        }.getOrDefault(JSONObject())
        obj.put(providerId, clean)
        prefs.edit().putString("provider_keys_json", obj.toString()).apply()
    }

    fun getConnectedProviderIds(): List<String> {
        val list = mutableSetOf<String>()
        runCatching {
            val obj = JSONObject(prefs.getString("provider_keys_json", "{}") ?: "{}")
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (obj.optString(k, "").isNotBlank()) list.add(k)
            }
        }
        if (apiKey.isNotBlank()) list.add(selectedProviderId)
        return list.toList()
    }

    var modelName: String
        get() = prefs.getString("model_name", AiProviders.byId(selectedProviderId).defaultModel)
            ?: AiProviders.byId(selectedProviderId).defaultModel
        set(value) = prefs.edit().putString("model_name", value.trim()).apply()

    var voiceFeedbackEnabled: Boolean
        get() = prefs.getBoolean("voice_feedback", true)
        set(value) = prefs.edit().putBoolean("voice_feedback", value).apply()

    var conversationalMode: Boolean
        get() = prefs.getBoolean("conversational_mode", true)
        set(value) = prefs.edit().putBoolean("conversational_mode", value).apply()

    var voiceEngine: String
        get() = prefs.getString("voice_engine", "opensource") ?: "opensource"
        set(value) = prefs.edit().putString("voice_engine", value).apply()

    var openSourceVoiceName: String
        get() = prefs.getString("os_voice_name", "en-US-AriaNeural") ?: "en-US-AriaNeural"
        set(value) = prefs.edit().putString("os_voice_name", value).apply()

    var elevenLabsApiKey: String
        get() = prefs.getString("elevenlabs_api_key", "") ?: ""
        set(value) = prefs.edit().putString("elevenlabs_api_key", value.trim()).apply()

    var elevenLabsVoiceId: String
        get() = prefs.getString("elevenlabs_voice_id", VoicePresets.elevenLabsVoices.first().id)
            ?: VoicePresets.elevenLabsVoices.first().id
        set(value) = prefs.edit().putString("elevenlabs_voice_id", value).apply()

    var autoExecuteEnabled: Boolean
        get() = prefs.getBoolean("auto_execute", true)
        set(value) = prefs.edit().putBoolean("auto_execute", value).apply()

    var showCursorEnabled: Boolean
        get() = prefs.getBoolean("show_cursor", true)
        set(value) = prefs.edit().putBoolean("show_cursor", value).apply()

    var islandCompactMode: Boolean
        get() = prefs.getBoolean("island_compact", false)
        set(value) = prefs.edit().putBoolean("island_compact", value).apply()

    var assistantAllowed: Boolean
        get() = prefs.getBoolean("assistant_allowed", false)
        set(value) = prefs.edit().putBoolean("assistant_allowed", value).apply()

    var remoteServerEnabled: Boolean
        get() = prefs.getBoolean("remote_server_enabled", false)
        set(value) = prefs.edit().putBoolean("remote_server_enabled", value).apply()

    var remotePin: String
        get() {
            var pin = prefs.getString("remote_pin", "") ?: ""
            if (pin.length != 6) {
                pin = (100000..999999).random().toString()
                prefs.edit().putString("remote_pin", pin).apply()
            }
            return pin
        }
        set(value) = prefs.edit().putString("remote_pin", value.trim()).apply()

    var linkedPcHost: String
        get() = prefs.getString("linked_pc_host", "") ?: ""
        set(value) = prefs.edit().putString("linked_pc_host", value.trim()).apply()

    var linkedPcPin: String
        get() = prefs.getString("linked_pc_pin", "") ?: ""
        set(value) = prefs.edit().putString("linked_pc_pin", value.trim()).apply()

    fun getShortcuts(): List<PangoliShortcut> {
        val raw = prefs.getString("shortcuts_json", null)
        if (raw.isNullOrBlank()) {
            return listOf(
                PangoliShortcut("sc_1", "Open Instagram", "Open Instagram"),
                PangoliShortcut("sc_2", "Open WhatsApp", "Open WhatsApp"),
                PangoliShortcut("sc_3", "YouTube Home", "Open YouTube")
            )
        }
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                PangoliShortcut(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    command = obj.getString("command")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveShortcuts(items: List<PangoliShortcut>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("command", item.command)
            )
        }
        prefs.edit().putString("shortcuts_json", arr.toString()).apply()
    }

    fun clearApiConfig() {
        prefs.edit()
            .remove("api_key")
            .remove("base_url")
            .remove("model_name")
            .apply()
    }

    fun getMemoryItems(): List<String> {
        val raw = prefs.getString("memory_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun addMemory(note: String) {
        val clean = note.trim()
        if (clean.isEmpty()) return
        val items = (getMemoryItems() + clean).takeLast(120)
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        prefs.edit().putString("memory_json", arr.toString()).apply()
    }

    fun recallMemory(query: String): String {
        val items = getMemoryItems()
        if (items.isEmpty()) return "I don't have anything saved in memory yet."
        val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 2 }
        val scored = items.mapNotNull { txt ->
            val low = txt.lowercase()
            val hits = tokens.count { low.contains(it) }
            if (hits > 0) hits to txt else null
        }.sortedByDescending { it.first }
        return if (scored.isNotEmpty()) {
            "I remember: " + scored.take(3).joinToString("; ") { it.second }
        } else {
            "Last saved: " + items.last()
        }
    }

    fun clearMemory() {
        prefs.edit().remove("memory_json").apply()
    }

    // --- Persistent Correction Memory ---
    fun getCorrections(): List<Pair<String, String>> {
        val raw = prefs.getString("corrections_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                obj.getString("from") to obj.getString("to")
            }
        }.getOrDefault(emptyList())
    }

    fun addCorrection(wrong: String, right: String) {
        val f = wrong.trim()
        val t = right.trim()
        if (f.isEmpty() || t.isEmpty()) return
        val updated = (getCorrections().filterNot { it.first.equals(f, ignoreCase = true) } + (f to t)).takeLast(60)
        val arr = JSONArray()
        updated.forEach { (from, to) ->
            arr.put(JSONObject().put("from", from).put("to", to))
        }
        prefs.edit().putString("corrections_json", arr.toString()).apply()
    }

    fun clearCorrections() {
        prefs.edit().remove("corrections_json").apply()
    }
}
