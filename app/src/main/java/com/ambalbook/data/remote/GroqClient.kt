package com.ambalbook.data.remote

import com.ambalbook.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

class AiUnavailableException(message: String) : Exception(message)

@Singleton
class GroqClient @Inject constructor(
    private val http: OkHttpClient,
    private val json: Json,
) {
    @Serializable
    private data class Msg(val role: String, val content: String)

    @Serializable
    private data class Format(val type: String)

    @Serializable
    private data class ChatRequest(
        val model: String,
        val messages: List<Msg>,
        val temperature: Double,
        @SerialName("response_format") val responseFormat: Format,
        @SerialName("reasoning_effort") val reasoningEffort: String,
        @SerialName("max_completion_tokens") val maxTokens: Int,
    )

    @Serializable
    private data class ChatResponse(val choices: List<Choice> = emptyList())

    @Serializable
    private data class Choice(val message: Msg? = null)

    val isConfigured: Boolean get() = BuildConfig.GROQ_KEY.isNotBlank()

    /** Отправляет запрос к gpt-oss-120b и возвращает JSON-строку ответа модели. */
    suspend fun completeJson(system: String, user: String, effort: String = "low"): String =
        withContext(Dispatchers.IO) {
            if (!isConfigured) throw AiUnavailableException("Ключ GROQ_KEY не задан в .env")
            val body = json.encodeToString(
                ChatRequest.serializer(),
                ChatRequest(
                    model = BuildConfig.GROQ_MODEL,
                    messages = listOf(Msg("system", system), Msg("user", user)),
                    temperature = 0.2,
                    responseFormat = Format("json_object"),
                    reasoningEffort = effort,
                    maxTokens = 4096,
                ),
            )
            val request = Request.Builder()
                .url("https://api.groq.com/openai/v1/chat/completions")
                .header("Authorization", "Bearer ${BuildConfig.GROQ_KEY}")
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(request).execute().use { resp ->
                val text = resp.body.string()
                if (!resp.isSuccessful) throw AiUnavailableException("Groq ${resp.code}: ${text.take(200)}")
                val parsed = json.decodeFromString(ChatResponse.serializer(), text)
                parsed.choices.firstOrNull()?.message?.content?.trim()
                    ?: throw AiUnavailableException("Пустой ответ модели")
            }
        }
}
