package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Explicit error categories for XKiro API calls (no silent fallbacks, no paid/Gemini switches).
 */
enum class XKiroErrorKind {
    NOT_CONFIGURED,
    AUTHENTICATION_FAILED,
    RATE_LIMITED,
    QUOTA_EXCEEDED,
    NETWORK_ERROR,
    MALFORMED_RESPONSE,
    SERVER_ERROR,
    INVALID_ENDPOINT
}

sealed class XKiroResult<out T> {
    data class Success<T>(val data: T, val modelUsed: String, val httpCode: Int) : XKiroResult<T>()
    data class Failure(
        val kind: XKiroErrorKind,
        val userMessageArabic: String,
        val httpCode: Int? = null,
        val detail: String = ""
    ) : XKiroResult<Nothing>()
}

data class XKiroConfig(
    val baseUrl: String,
    val modelId: String,
    val apiKey: String,
    val proxyUrl: String = ""
) {
    val isUsingProxy: Boolean
        get() = proxyUrl.isNotBlank()

    val isConfigured: Boolean
        get() = if (isUsingProxy) {
            isSafeHttpsUrl(proxyUrl)
        } else {
            apiKey.isNotBlank() &&
                apiKey != "USER_PROVIDED_SECRET" &&
                apiKey != "YOUR_API_KEY" &&
                isSafeHttpsUrl(baseUrl)
        }

    fun chatCompletionsEndpoint(): String {
        if (isUsingProxy) return proxyUrl.trim()
        val normalized = baseUrl.trim().trimEnd('/')
        return if (normalized.endsWith("/chat/completions")) normalized else "$normalized/chat/completions"
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.xkiro.com/v1"
        const val DEFAULT_MODEL_ID = "qwen/qwen3.8-max:free"

        fun fromBuildConfig(): XKiroConfig {
            val baseUrl = BuildConfig.AI_BASE_URL.ifBlank { DEFAULT_BASE_URL }
            val modelId = BuildConfig.AI_MODEL.ifBlank { DEFAULT_MODEL_ID }
            val apiKey = BuildConfig.AI_API_KEY
            return XKiroConfig(
                baseUrl = baseUrl,
                modelId = modelId,
                apiKey = apiKey,
                proxyUrl = ""
            )
        }

        fun isSafeHttpsUrl(url: String): Boolean {
            return runCatching {
                val uri = URI(url.trim())
                uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
            }.getOrDefault(false)
        }
    }
}

/**
 * OpenAI-compatible client exclusively targeting XKiro API (`qwen/qwen3.8-max:free`).
 * - Strictly refuses to use Gemini or any fallback/paid provider.
 * - Never logs, prints, or persists API keys to SharedPreferences or UI.
 * - Surfaces authentication, rate-limit, quota, server, and malformed-response errors explicitly.
 */
class XKiroAiClient(
    private val configProvider: () -> XKiroConfig = { XKiroConfig.fromBuildConfig() },
    private val httpClient: OkHttpClient = defaultClient
) {
    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
        }

        /**
         * Pure helper to parse OpenAI-compatible chat completion JSON safely.
         */
        fun extractAssistantContent(rawJson: String): String? {
            if (rawJson.isBlank()) return null
            return runCatching {
                val root = JSONObject(rawJson)
                val choices = root.optJSONArray("choices") ?: return null
                if (choices.length() == 0) return null
                val first = choices.optJSONObject(0) ?: return null
                val message = first.optJSONObject("message") ?: return null
                val content = message.optString("content", "").trim()
                content.takeIf { it.isNotEmpty() }
            }.getOrNull()
        }

        /**
         * Pure helper to map HTTP errors without exposing secret headers.
         */
        fun mapHttpError(code: Int, body: String): XKiroResult.Failure {
            val errorMsg = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
            }.getOrDefault("")
            val lower = (errorMsg + " " + body).lowercase()
            return when {
                code == 401 || code == 403 -> XKiroResult.Failure(
                    kind = XKiroErrorKind.AUTHENTICATION_FAILED,
                    userMessageArabic = "فشل التحقق من مفتاح XKiro API. تأكد من صحة AI_API_KEY في الإعدادات السرية.",
                    httpCode = code,
                    detail = errorMsg.ifBlank { "HTTP $code" }
                )
                code == 429 && (lower.contains("quota") || lower.contains("insufficient") || lower.contains("limit exceeded")) ->
                    XKiroResult.Failure(
                        kind = XKiroErrorKind.QUOTA_EXCEEDED,
                        userMessageArabic = "تم استنفاد حصة الاستخدام المجانية الحالية في XKiro API.",
                        httpCode = code,
                        detail = errorMsg.ifBlank { "Quota exceeded" }
                    )
                code == 429 -> XKiroResult.Failure(
                    kind = XKiroErrorKind.RATE_LIMITED,
                    userMessageArabic = "تم تجاوز حد الطلبات المؤقت لخدمة XKiro API. يرجى المحاولة بعد قليل.",
                    httpCode = code,
                    detail = errorMsg.ifBlank { "Rate limited" }
                )
                code == 402 -> XKiroResult.Failure(
                    kind = XKiroErrorKind.QUOTA_EXCEEDED,
                    userMessageArabic = "يتطلب الطلب رصيداً أو انتهت الحصة المجانية، ولن ينتقل التطبيق لأي مزود مدفوع.",
                    httpCode = code,
                    detail = errorMsg.ifBlank { "HTTP 402" }
                )
                code in 500..599 -> XKiroResult.Failure(
                    kind = XKiroErrorKind.SERVER_ERROR,
                    userMessageArabic = "خطأ مؤقت في خادم XKiro API (رمز $code).",
                    httpCode = code,
                    detail = errorMsg.ifBlank { "HTTP $code" }
                )
                else -> XKiroResult.Failure(
                    kind = XKiroErrorKind.SERVER_ERROR,
                    userMessageArabic = "رفض خادم XKiro API الطلب (رمز $code).",
                    httpCode = code,
                    detail = errorMsg.ifBlank { "HTTP $code" }
                )
            }
        }
    }

    fun isConfigured(): Boolean = configProvider().isConfigured

    suspend fun chatCompletion(
        systemPrompt: String,
        userPrompt: String,
        temperature: Double = 0.1,
        maxTokens: Int = 600
    ): XKiroResult<String> = withContext(Dispatchers.IO) {
        val cfg = configProvider()
        val endpoint = cfg.chatCompletionsEndpoint()
        if (!XKiroConfig.isSafeHttpsUrl(endpoint)) {
            return@withContext XKiroResult.Failure(
                kind = XKiroErrorKind.INVALID_ENDPOINT,
                userMessageArabic = "رابط خدمة XKiro API غير صالح أو لا يستخدم HTTPS."
            )
        }
        if (!cfg.isConfigured) {
            return@withContext XKiroResult.Failure(
                kind = XKiroErrorKind.NOT_CONFIGURED,
                userMessageArabic = "مفتاح XKiro API غير مُعدّ حالياً (AI_API_KEY). تم تفعيل البحث المحلي المباشر فقط دون أي مزود بديل."
            )
        }

        val payload = JSONObject()
            .put("model", cfg.modelId)
            .put("temperature", temperature.coerceIn(0.0, 1.0))
            .put("max_tokens", maxTokens.coerceIn(32, 2048))
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userPrompt))
            )

        val reqBuilder = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")

        // When using a server-side proxy, the key lives on the server and is never attached by the APK.
        if (!cfg.isUsingProxy) {
            reqBuilder.header("Authorization", "Bearer ${cfg.apiKey}")
        }

        try {
            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext mapHttpError(response.code, rawBody)
                }
                val content = extractAssistantContent(rawBody)
                    ?: return@withContext XKiroResult.Failure(
                        kind = XKiroErrorKind.MALFORMED_RESPONSE,
                        userMessageArabic = "وصل رد غير مكتمل أو غير متوقع من XKiro API.",
                        httpCode = response.code
                    )
                XKiroResult.Success(
                    data = content,
                    modelUsed = cfg.modelId,
                    httpCode = response.code
                )
            }
        } catch (e: IOException) {
            XKiroResult.Failure(
                kind = XKiroErrorKind.NETWORK_ERROR,
                userMessageArabic = "تعذّر الاتصال بخادم XKiro API. تحقق من اتصال الإنترنت.",
                detail = e.javaClass.simpleName
            )
        } catch (e: Exception) {
            XKiroResult.Failure(
                kind = XKiroErrorKind.MALFORMED_RESPONSE,
                userMessageArabic = "حدث خطأ غير متوقع أثناء معالجة رد الذكاء الاصطناعي.",
                detail = e.javaClass.simpleName
            )
        }
    }

    /**
     * Minimal connectivity test that never leaks secrets in its output.
     */
    suspend fun testConnectivity(): XKiroResult<String> {
        return chatCompletion(
            systemPrompt = "Reply with OK only.",
            userPrompt = "ping",
            temperature = 0.0,
            maxTokens = 8
        )
    }
}
