package com.noyon.sadiaai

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

enum class AiProvider { OPENAI, GEMINI }

class KeyStore(context: Context) {
    private val master = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
    private val prefs = EncryptedSharedPreferences.create(context, "sadia_secure_settings", master,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    fun save(provider: AiProvider, key: String) { prefs.edit().putString(provider.name, key.trim()).apply() }
    fun get(provider: AiProvider): String = prefs.getString(provider.name, "").orEmpty()
    fun selected(): AiProvider = runCatching { AiProvider.valueOf(prefs.getString("PROVIDER", "GEMINI")!!) }.getOrDefault(AiProvider.GEMINI)
    fun select(provider: AiProvider) { prefs.edit().putString("PROVIDER", provider.name).apply() }
}

class ChatEngine(private val keys: KeyStore) {
    private val client = OkHttpClient.Builder().callTimeout(60, TimeUnit.SECONDS).build()
    suspend fun ask(provider: AiProvider, prompt: String): String = withContext(Dispatchers.IO) {
        val key = keys.get(provider)
        require(key.isNotBlank()) { "Settings থেকে " + provider.name + " API key যোগ করো।" }
        val payload = if (provider == AiProvider.OPENAI) JSONObject()
            .put("model", "gpt-4o-mini")
            .put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", "You are SADIA AI, a helpful Bengali-first assistant."))
                .put(JSONObject().put("role", "user").put("content", prompt)))
        else JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "You are SADIA AI, a helpful Bengali-first assistant.\n" + prompt)))))
        val url = if (provider == AiProvider.OPENAI) "https://api.openai.com/v1/chat/completions"
            else "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=" + key
        val request = Request.Builder().url(url).post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .apply { if (provider == AiProvider.OPENAI) header("Authorization", "Bearer " + key) }.build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) error("AI server error " + response.code + ": " + body.take(300))
            val result = JSONObject(body)
            if (provider == AiProvider.OPENAI) result.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            else result.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
        }
    }
}
