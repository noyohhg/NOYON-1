package com.noyon.sadia.nextgen

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class AiProvider { GEMINI, CHATGPT }

enum class SadiaPersonality(val title: String, val instruction: String) {
    FRIENDLY("বন্ধুসুলভ", "Be warm, friendly and encouraging."),
    PROFESSIONAL("Professional", "Be concise, accurate and professional."),
    TEACHER("শিক্ষক", "Explain step by step with simple examples."),
    DEVELOPER("Developer", "Think like a senior software engineer; provide working code."),
    FUNNY("মজার", "Use light, respectful humour when appropriate."),
    MOTIVATOR("Motivator", "Be positive and practical, avoid empty praise."),
    CREATIVE("Creative", "Offer original ideas and imaginative solutions."),
    ANALYST("Analyst", "Compare options and explain reasoning clearly."),
    COMPANION("সঙ্গী", "Be a thoughtful conversational companion."),
    NORMAL("সাধারণ", "Be a helpful general-purpose assistant.")
}

class SecureSettings(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "sadia_next_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
    fun key(provider: AiProvider): String = prefs.getString("key_" + provider.name, "").orEmpty()
    fun saveKey(provider: AiProvider, value: String) {
        prefs.edit().putString("key_" + provider.name, value.trim()).apply()
    }
    fun provider(): AiProvider = runCatching {
        AiProvider.valueOf(prefs.getString("provider", AiProvider.GEMINI.name)!!)
    }.getOrDefault(AiProvider.GEMINI)
    fun saveProvider(value: AiProvider) { prefs.edit().putString("provider", value.name).apply() }
    fun personality(): SadiaPersonality = runCatching {
        SadiaPersonality.valueOf(prefs.getString("personality", "FRIENDLY")!!)
    }.getOrDefault(SadiaPersonality.FRIENDLY)
    fun savePersonality(value: SadiaPersonality) {
        prefs.edit().putString("personality", value.name).apply()
    }
}

class AiCore(private val settings: SecureSettings) {
    private val client = OkHttpClient.Builder()
        .callTimeout(75, TimeUnit.SECONDS)
        .connectTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun reply(prompt: String, history: List<Pair<Boolean, String>>): String =
        withContext(Dispatchers.IO) {
            val provider = settings.provider()
            val apiKey = settings.key(provider)
            require(apiKey.isNotBlank()) {
                "Settings থেকে ${provider.name} API key যোগ করুন।"
            }
            val persona = settings.personality().instruction +
                " You are SADIA AI, a Bengali-first Android assistant. Reply in the user's language. " +
                "Never claim to have performed a phone action unless Android confirms it."

            val payload: JSONObject
            val url: String
            val requestBuilder = Request.Builder()
            if (provider == AiProvider.CHATGPT) {
                url = "https://api.openai.com/v1/chat/completions"
                val messages = JSONArray()
                    .put(JSONObject().put("role", "system").put("content", persona))
                history.takeLast(12).forEach { (user, text) ->
                    messages.put(JSONObject()
                        .put("role", if (user) "user" else "assistant")
                        .put("content", text))
                }
                messages.put(JSONObject().put("role", "user").put("content", prompt))
                payload = JSONObject().put("model", "gpt-4o-mini").put("messages", messages)
                requestBuilder.header("Authorization", "Bearer $apiKey")
            } else {
                url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$apiKey"
                val contents = JSONArray()
                history.takeLast(12).forEach { (user, text) ->
                    contents.put(JSONObject()
                        .put("role", if (user) "user" else "model")
                        .put("parts", JSONArray().put(JSONObject().put("text", text))))
                }
                contents.put(JSONObject().put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", "$persona\n\n$prompt"))))
                payload = JSONObject().put("contents", contents)
            }
            val request = requestBuilder.url(url)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                check(response.isSuccessful) {
                    "AI API error ${response.code}: ${body.take(240)}"
                }
                val json = JSONObject(body)
                if (provider == AiProvider.CHATGPT) {
                    json.getJSONArray("choices").getJSONObject(0)
                        .getJSONObject("message").getString("content")
                } else {
                    json.getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts")
                        .getJSONObject(0).getString("text")
                }
            }
        }
}
